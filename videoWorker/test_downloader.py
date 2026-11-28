import json
import subprocess
import unittest
from unittest.mock import patch
import downloader as d
import sys
import tempfile


class DurationTest(unittest.TestCase):
    def test_social_metadata_never_downloads_media_to_measure_duration(self):
        source={'title':'Recipe','description':'200 g flour. Mix and cook.','duration':None}
        with tempfile.TemporaryDirectory() as directory, patch.object(sys,'argv',['downloader.py','https://www.instagram.com/reel/ABC123/','metadata',directory]), patch.object(d,'YoutubeDL') as ydl, patch.object(d,'measured_duration') as probe:
            ydl.return_value.__enter__.return_value.extract_info.return_value=source
            with patch('builtins.print') as output: d.main()
            ydl.return_value.__enter__.return_value.extract_info.assert_called_once_with('https://www.instagram.com/reel/ABC123/',download=False)
            probe.assert_not_called()
            self.assertIsNone(json.loads(output.call_args.args[0])['durationSeconds'])
    def test_measures_local_media_with_network_protocols_disabled(self):
        with patch.object(d.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0, b'{"format":{"duration":"42.75"}}')) as run:
            self.assertEqual(d.measured_duration('/tmp/media.mp4'), 42.75)
            self.assertEqual(run.call_args.args[0][-1], '/tmp/media.mp4')
            self.assertIn('file,pipe', run.call_args.args[0])
            self.assertEqual(run.call_args.kwargs['timeout'], 15)

    def test_rejects_unknown_invalid_and_overlong_media(self):
        for raw, error in [('{}','duration_unavailable'), ('{"format":{}}','duration_unavailable'),
                           ('{"format":{"duration":"nan"}}','duration_unavailable'),
                           ('{"format":{"duration":"0"}}','duration_unavailable'),
                           ('{"format":{"duration":"1201"}}','video_too_long')]:
            with self.subTest(raw=raw), patch.object(d.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0, raw.encode())):
                with self.assertRaisesRegex(ValueError, error): d.measured_duration('/tmp/media.mp4')

    def test_probe_timeout_fails_closed(self):
        with patch.object(d.subprocess, 'run', side_effect=subprocess.TimeoutExpired('ffprobe', 15)):
            with self.assertRaisesRegex(ValueError, 'duration_unavailable'): d.measured_duration('/tmp/media.mp4')

if __name__ == '__main__': unittest.main()
