FROM node:22-bookworm-slim
RUN apt-get update && apt-get install -y --no-install-recommends python3 python3-venv ffmpeg ca-certificates \
    && rm -rf /var/lib/apt/lists/*
RUN python3 -m venv /opt/video && /opt/video/bin/pip install --no-cache-dir 'yt-dlp[default]==2026.11.23'
RUN useradd --system --gid video --create-home video
WORKDIR /app
COPY worker.py downloader.py test_*.py /app/
USER video
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["/opt/video/bin/python", "/app/worker.py"]
