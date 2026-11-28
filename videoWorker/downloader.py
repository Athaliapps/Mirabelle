"""Unprivileged downloader subprocess. No application/provider credentials are inherited."""
import ipaddress
import json
import math
import resource
import socket
import subprocess
import sys
import urllib.parse
from pathlib import Path

# Check every address resolution, including redirects and media/subtitle hosts.
original_getaddrinfo = socket.getaddrinfo

def public_getaddrinfo(host, *args, **kwargs):
    result = original_getaddrinfo(host, *args, **kwargs)
    if any(not ipaddress.ip_address(row[4][0]).is_global for row in result):
        raise OSError("non-public destination")
    return result

if __name__ == '__main__':
    socket.getaddrinfo = public_getaddrinfo
    resource.setrlimit(resource.RLIMIT_FSIZE, (105_000_000, 105_000_000))
    resource.setrlimit(resource.RLIMIT_CPU, (120, 120))

from yt_dlp import YoutubeDL
from yt_dlp.utils import DownloadError

class Quiet:
    def debug(self, *args): pass
    def warning(self, *args): pass
    def error(self, *args): pass


def check(info, *, incomplete=False):
    if info.get('is_live') or info.get('live_status') in ('is_live', 'is_upcoming'):
        return 'live_not_supported'
    duration = info.get('duration')
    if duration is not None and duration > 1200:
        return 'video_too_long'


def media_file(directory):
    files = [p for p in Path(directory).glob('media.*') if p.is_file() and p.suffix not in ('.part', '.ytdl')]
    if len(files) != 1 or files[0].stat().st_size > 100_000_000:
        raise ValueError('source_too_large')
    return files[0]


def measured_duration(path):
    # Instagram can omit duration entirely. Validate the bounded local media before
    # any paid processing rather than inventing a duration or rejecting every Reel.
    try:
        result = subprocess.run(['ffprobe', '-v', 'error', '-protocol_whitelist', 'file,pipe',
            '-show_entries', 'format=duration', '-of', 'json', str(path)],
            capture_output=True, timeout=15, check=True)
        duration = float(json.loads(result.stdout)['format']['duration'])
        if not math.isfinite(duration) or duration <= 0:
            raise ValueError('duration_unavailable')
    except (subprocess.SubprocessError, KeyError, TypeError, ValueError):
        raise ValueError('duration_unavailable') from None
    if duration > 1200:
        raise ValueError('video_too_long')
    return duration


def main():
    url, mode, directory = sys.argv[1:]
    def progress(item):
        if item.get('downloaded_bytes', 0) > 100_000_000 or sum(p.stat().st_size for p in Path(directory).glob('media.*') if p.is_file()) > 100_000_000:
            raise DownloadError('source_too_large')
    options = dict(
        quiet=True, no_warnings=True, logger=Quiet(), noplaylist=True,
        socket_timeout=12, retries=1, fragment_retries=1, cachedir=False,
        max_filesize=100_000_000, match_filter=check,
        allowed_extractors=['youtube', 'youtube:tab', 'tiktok', 'tiktok:vm', 'instagram'],
        enable_file_urls=False, js_runtimes={'node': {}}, remote_components=set(),
        format='bestvideo[height<=480]+bestaudio/best[height<=480]/worstvideo+worstaudio/worst',
        merge_output_format='mp4',
        postprocessor_args={'Merger+ffmpeg_i': ['-protocol_whitelist', 'file,pipe']},
        outtmpl=str(Path(directory) / 'media.%(ext)s'),
        progress_hooks=[progress], hls_prefer_native=True,
        external_downloader={'default': 'native'},
    )
    try:
        with YoutubeDL(options) as ydl:
            info = ydl.extract_info(url, download=mode == 'download')
            if not info or info.get('_type') in ('playlist', 'multi_video'):
                raise ValueError('not_video')
            failure = check(info)
            if failure: raise ValueError(failure)
            duration = info.get('duration')
            if mode == 'download':
                duration = measured_duration(media_file(directory))
            social_metadata = mode == 'metadata' and urllib.parse.urlsplit(url).hostname in (
                'www.instagram.com', 'instagram.com', 'www.tiktok.com', 'vm.tiktok.com', 'vt.tiktok.com')
            if not (duration is None and social_metadata):
                if not duration or not math.isfinite(duration) or duration <= 0: raise ValueError('duration_unavailable')
            result = dict(title=(info.get('title') or '')[:2000],
                          author=(info.get('uploader') or '')[:2000],
                          description=(info.get('description') or '')[:100000],
                          durationSeconds=duration, language=info.get('language'))
            if mode == 'download':
                result['file'] = str(media_file(directory))
            print(json.dumps(result))
    except Exception as error:
        text = str(error).lower()
        known = next((code for code in ('video_too_long', 'live_not_supported', 'duration_unavailable', 'source_too_large', 'not_video') if code in text), None)
        print(json.dumps({'error': known or 'video_unavailable'}))
        sys.exit(1)

if __name__ == '__main__': main()
