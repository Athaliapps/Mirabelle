FROM node:22-alpine3.25 AS node
FROM alpine:3.25
COPY --from=node /usr/local/bin/node /usr/local/bin/node
RUN apk upgrade --no-cache \
    && apk add --no-cache python3 ffmpeg ca-certificates libstdc++
RUN python3 -m venv /opt/video \
    && /opt/video/bin/python -m pip install --no-cache-dir 'yt-dlp[default]==2026.11.23' \
    && /opt/video/bin/python -m pip uninstall --yes pip
RUN addgroup -S mirabelle-video && adduser -S -G mirabelle-video mirabelle-video
WORKDIR /app
COPY worker.py downloader.py test_*.py /app/
USER mirabelle-video
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["/opt/video/bin/python", "/app/worker.py"]
