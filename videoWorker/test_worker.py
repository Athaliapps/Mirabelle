import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('worker', Path(__file__).with_name('worker.py'))
w = importlib.util.module_from_spec(spec)
spec.loader.exec_module(w)

class WorkerTest(unittest.TestCase):
    def test_startup_requires_both_credentials(self):
        for env in ({'MIRABELLE_VIDEO_WORKER_TOKEN': 'x' * 32},
                    {'OPENAI_API_KEY': 'test'}, {'OPENAI_API_KEY': 'test', 'MIRABELLE_VIDEO_WORKER_TOKEN': 'short'}):
            with self.subTest(names=env.keys()):
                child = subprocess.run([sys.executable, str(w.ROOT / 'worker.py')], env=env,
                                       capture_output=True, text=True, timeout=5)
                self.assertNotEqual(child.returncode, 0)
                self.assertIn('Worker credentials are required', child.stderr)

    def test_url_allowlist(self):
        self.assertEqual(w.normalize('https://youtu.be/abcdefghijk?si=tracker'), ('https://www.youtube.com/watch?v=abcdefghijk', 'youtube'))
        for url in ['http://youtu.be/abcdefghijk', 'https://www.youtube.com.evil.test/watch?v=abcdefghijk', 'https://127.0.0.1/', 'https://youtube.com@127.0.0.1/', 'https://www.youtube.com/watch?v=abcdefghijk&list=123', 'https://instagram.com/accounts/login', 'https://vm.tiktok.com:443/abcd/']:
            with self.assertRaises(w.Failure): w.normalize(url)

    def test_instagram_creator_reel_urls(self):
        for path in ['/hervecuisine/reel/DeWBLJgBEAH/', '/chef.name/reels/DeWBLJgBEAH?igsh=tracking', '/reel/DeWBLJgBEAH/']:
            self.assertEqual(w.normalize('https://www.instagram.com' + path), ('https://www.instagram.com/reel/DeWBLJgBEAH/', 'instagram'))
        for path in ['/hervecuisine/', '/hervecuisine/reel/', '/a/b/reel/DeWBLJgBEAH/', '/hervecuisine/reel/DeWBLJgBEAH/extra']:
            with self.assertRaises(w.Failure): w.normalize('https://www.instagram.com' + path)

    def test_downloader_has_no_credentials(self):
        with tempfile.TemporaryDirectory() as directory:
            script = Path(directory) / 'downloader.py'
            script.write_text(
                'import json, os\n'
                'print(json.dumps({"durationSeconds": 1, "environment": dict(os.environ)}))\n'
            )
            secrets = {'OPENAI_API_KEY': 'key', 'MIRABELLE_VIDEO_WORKER_TOKEN': 'token',
                       'FLY_API_TOKEN': 'token', 'MIRABELLE_AI_API_KEY': 'key',
                       'UNRELATED_SECRET': 'secret'}
            with patch.dict(w.os.environ, secrets), patch.object(w, 'ROOT', Path(directory)):
                result = w.download('https://youtu.be/abcdefghijk', 'metadata', directory)
            self.assertTrue(secrets.keys().isdisjoint(result['environment']))
            self.assertEqual(result['environment']['HOME'], directory)
            self.assertEqual(result['environment']['TMPDIR'], directory)

    def test_duration_bounds(self):
        for value in [0, 1201, None]:
            with patch.object(w, 'run', return_value=json.dumps({'durationSeconds':value}).encode()):
                with self.assertRaises(w.Failure): w.download('https://youtu.be/abcdefghijk', 'metadata', '/tmp')

    def test_social_metadata_can_defer_missing_duration_but_media_cannot(self):
        for url in ['https://www.instagram.com/reel/ABC123/', 'https://www.tiktok.com/@chef/video/123456789']:
            with patch.object(w, 'run', return_value=b'{"durationSeconds":null}'):
                self.assertIsNone(w.download(url, 'metadata', '/tmp')['durationSeconds'])
                with self.assertRaises(w.Failure): w.download(url, 'download', '/tmp')

    def test_caption_check_is_social_only_and_has_a_bounded_strict_response(self):
        source={'platform':'instagram','description':'200 g flour. Add 20 ml water, mix and cook in a pan.'}
        response={'choices':[{'finish_reason':'stop','message':{'content':'{"complete":true,"preparationEvidence":"Add 20 ml water, mix and cook in a pan."}'}}]}
        with patch.object(w, 'openai', return_value=response) as call:
            self.assertTrue(w.description_recipe_complete(source))
            self.assertEqual(call.call_args.kwargs['timeout'],12)
            payload=json.loads(call.call_args.args[1]); self.assertTrue(payload['response_format']['json_schema']['strict'])
            self.assertEqual(payload['messages'][1]['content'],source['description'])
            call.reset_mock()
            self.assertFalse(w.description_recipe_complete(source|{'platform':'youtube'}))
            self.assertFalse(w.description_recipe_complete(source|{'description':''}))
            call.assert_not_called()

    def test_metadata_does_not_request_media_even_for_complete_captions(self):
        for platform,url in [('instagram','https://www.instagram.com/reel/ABC123/'),('tiktok','https://www.tiktok.com/@chef/video/123456789')]:
            with patch.object(w,'download',return_value={'durationSeconds':None,'description':'Complete recipe text'}) as download, patch.object(w,'description_recipe_complete',return_value=True):
                source=w.metadata(url)
                self.assertTrue(source['descriptionRecipeComplete'])
                self.assertEqual(source['platform'],platform)
                self.assertEqual(download.call_args.args[1],'metadata')
                self.assertEqual(download.call_count,1)

    def test_caption_check_rejects_unfinished_or_non_boolean_provider_results(self):
        for finish,content in [('length','{"complete":true}'),('stop','{"complete":"true"}'),('stop','{}')]:
            response={'choices':[{'finish_reason':finish,'message':{'content':content}}]}
            with patch.object(w,'openai',return_value=response):
                with self.assertRaises(w.Failure): w.description_recipe_complete({'platform':'tiktok','description':'Recipe text'})

    def test_caption_shortcut_requires_preparation_evidence_from_the_description(self):
        for evidence in ['', 'Invented mixing instructions']:
            response={'choices':[{'finish_reason':'stop','message':{'content':json.dumps({'complete':True,'preparationEvidence':evidence})}}]}
            with patch.object(w,'openai',return_value=response):
                self.assertFalse(w.description_recipe_complete({'platform':'instagram','description':'Ingredients only'}))

    def test_replays_pending_job_without_rebilling(self):
        w.JOBS.clear()
        with patch.object(w.POOL, 'submit') as submit:
            first = w.transcript('https://youtu.be/abcdefghijk', 'tenant:request1')
            second = w.transcript('https://youtu.be/abcdefghijk', 'tenant:request1', first['jobId'])
            self.assertEqual(first, second)
            self.assertEqual(submit.call_count, 1)
            with self.assertRaises(w.Failure): w.transcript('https://youtu.be/abcdefghijk', 'other:request1', first['jobId'])
        w.SLOTS.release()
        w.JOBS.clear()

    def test_audio_multipart_is_bounded(self):
        with tempfile.TemporaryDirectory() as tmp:
            audio=Path(tmp)/'audio.mp3'; audio.write_bytes(b'mp3 audio')
            with patch.object(w, 'openai', return_value={'text':'200 g flour'}) as call:
                self.assertEqual(w.transcribe(audio), '200 g flour')
                self.assertIn(b'name="file"', call.call_args.args[1])
                self.assertIn(b'name="prompt"', call.call_args.args[1])
                self.assertIn(b'do not infer missing quantities', call.call_args.args[1])
                self.assertIn(b'mp3 audio', call.call_args.args[1])

    def test_frame_observations_validate_indexes(self):
        response={'choices':[{'finish_reason':'stop','message':{'content':json.dumps({'observations':[{'frame':0,'text':'200 g flour'},{'frame':99,'text':'forged'}]})}}]}
        with tempfile.TemporaryDirectory() as tmp:
            frame=Path(tmp)/'frame.jpg'; frame.write_bytes(b'jpeg')
            with patch.object(w, 'openai', return_value=response):
                self.assertEqual(w.read_frames([frame]), [{'frame':0,'text':'200 g flour'}])

if __name__=='__main__': unittest.main()
