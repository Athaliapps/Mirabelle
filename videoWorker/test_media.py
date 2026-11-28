import base64
import json
import os
import shutil
import subprocess
import tempfile
import threading
import unittest
from contextlib import contextmanager
from email import policy
from email.parser import BytesParser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from unittest.mock import patch
from urllib.request import Request

import worker


class Provider(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_POST(self):
        body = self.rfile.read(int(self.headers['Content-Length']))
        self.server.calls.append((self.path, self.headers, body))
        if self.path == '/v1/audio/transcriptions':
            result = {'text': 'Mix the flour.'}
        elif self.path == '/v1/chat/completions':
            notes = {'observations': [{'frame': 0, 'text': '200 g flour'}]}
            result = {'choices': [{'finish_reason': 'stop', 'message': {'content': json.dumps(notes)}}]}
        else:
            self.send_error(404)
            return
        self.send_response(200)
        self.end_headers()
        self.wfile.write(json.dumps(result).encode())


@contextmanager
def local_provider():
    with ThreadingHTTPServer(('127.0.0.1', 0), Provider) as server:
        server.calls = []
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()

        def local_request(url, **kwargs):
            prefix = 'https://api.openai.com/v1/'
            if not url.startswith(prefix):
                raise ValueError('Unexpected provider URL')
            path = url[len(prefix):]
            return Request(f'http://127.0.0.1:{server.server_port}/v1/{path}', **kwargs)

        try:
            with patch.object(worker.urllib.request, 'Request', local_request):
                yield server.calls
        finally:
            server.shutdown()
            thread.join()


def create_clip(path):
    subprocess.run(['ffmpeg', '-nostdin', '-v', 'error', '-f', 'lavfi',
                    '-i', 'color=c=red:s=48x48:r=6', '-f', 'lavfi',
                    '-i', 'sine=frequency=400', '-t', '2', '-c:v', 'mpeg4',
                    '-c:a', 'aac', str(path)], check=True, timeout=30)


def check_media_process_environment(directory):
    for name in ('ffprobe', 'ffmpeg'):
        executable = shutil.which(name)
        if not executable:
            raise FileNotFoundError(name)
        wrapper = directory / name
        wrapper.write_text(
            '#!/bin/sh\n'
            'if [ -n "$OPENAI_API_KEY$MIRABELLE_VIDEO_WORKER_TOKEN$UNRELATED_SECRET" ]; then\n'
            '  exit 2\n'
            'fi\n'
            f'exec "{executable}" "$@"\n'
        )
        wrapper.chmod(0o755)
    return {'PATH': f"{directory}{os.pathsep}{os.environ['PATH']}", 'UNRELATED_SECRET': 'sentinel',
            'OPENAI_API_KEY': 'offline-key', 'MIRABELLE_VIDEO_WORKER_TOKEN': 'offline-token'}


class MediaTest(unittest.TestCase):
    def test_import_uses_local_media_and_an_offline_provider(self):
        job = {}
        with tempfile.TemporaryDirectory() as temp, local_provider() as calls:
            root = Path(temp)
            clip = root / 'fixture.mp4'
            create_clip(clip)

            def local_download(url, mode, directory):
                self.assertEqual(mode, 'download')
                dest = Path(directory) / 'media.mp4'
                shutil.copyfile(clip, dest)
                return {'file': str(dest), 'durationSeconds': 2}

            with patch.dict(os.environ, check_media_process_environment(root)), \
                 patch.object(worker, 'download', local_download), patch.object(worker, 'KEY', 'offline-key'), \
                 patch.dict(worker.JOBS, {'test': job}):
                self.assertTrue(worker.SLOTS.acquire(blocking=False))
                worker.process('https://youtu.be/abcdefghijk', 'test')

        self.assertNotIn('error', job)
        self.assertEqual(job['result']['segments'], [
            {'text': 'Mix the flour.', 'offsetMs': None, 'kind': 'speech'},
            {'text': '200 g flour', 'offsetMs': 500, 'kind': 'visual'},
        ])
        self.assertEqual([call[0] for call in calls], ['/v1/audio/transcriptions', '/v1/chat/completions'])
        self.assertTrue(all(headers['Authorization'] == 'Bearer offline-key' for _, headers, _ in calls))
        self.check_audio(calls[0])
        self.check_frames(calls[1][2])

    def check_audio(self, call):
        _, headers, body = call
        mime = BytesParser(policy=policy.default).parsebytes(
            f"Content-Type: {headers['Content-Type']}\r\n\r\n".encode() + body)
        parts = {part.get_param('name', header='content-disposition'): part for part in mime.iter_parts()}
        self.assertEqual(parts['model'].get_content().strip(), worker.TRANSCRIBE_MODEL)
        self.assertEqual(parts['file'].get_filename(), 'audio.mp3')
        self.assertTrue(parts['file'].get_payload(decode=True).startswith(b'ID3'))

    def check_frames(self, body):
        content = json.loads(body)['messages'][0]['content']
        frames = [part['image_url']['url'] for part in content if part['type'] == 'image_url']
        self.assertEqual(len(frames), 2)
        for frame in frames:
            data = base64.b64decode(frame.removeprefix('data:image/jpeg;base64,'))
            self.assertTrue(data.startswith(b'\xff\xd8'))
