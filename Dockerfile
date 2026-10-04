FROM gradle:8.10-jdk21 AS build

USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends libatomic1 \
    && rm -rf /var/lib/apt/lists/*
USER gradle

WORKDIR /app

COPY --chown=gradle:gradle gradle/ gradle/
COPY --chown=gradle:gradle gradlew ./
COPY --chown=gradle:gradle build.gradle.kts settings.gradle.kts gradle.properties ./
# settings.gradle.kts includes :androidApp, but the production image only builds server/web
# artifacts. Keep an empty project directory so Gradle can configure the included project
# without requiring the Android SDK in this Docker build stage.
RUN mkdir -p shared server composeApp androidApp brandTokens
COPY --chown=gradle:gradle shared/build.gradle.kts shared/build.gradle.kts
COPY --chown=gradle:gradle server/build.gradle.kts server/build.gradle.kts
COPY --chown=gradle:gradle composeApp/build.gradle.kts composeApp/build.gradle.kts
COPY --chown=gradle:gradle brandTokens/build.gradle.kts brandTokens/build.gradle.kts

RUN ./gradlew dependencies --no-daemon || true

COPY --chown=gradle:gradle shared/src shared/src
COPY --chown=gradle:gradle server/src server/src
COPY --chown=gradle:gradle composeApp/src composeApp/src
COPY --chown=gradle:gradle brandTokens/src brandTokens/src

RUN ./gradlew :server:shadowJar :composeApp:wasmJsBrowserDistribution --no-daemon

FROM eclipse-temurin:21-jre-alpine AS runtime

ARG MIRABELLE_BUILD_VERSION
# A new release version invalidates this layer; security rebuilds should also use
# --no-cache-filter runtime so apk --no-cache cannot be confused with Docker's cache.
RUN apk upgrade --no-cache

WORKDIR /app

COPY --from=build /app/server/build/libs/mirabelle-server.jar app.jar
COPY --from=build /app/composeApp/build/dist/wasmJs/productionExecutable/ static/

RUN mkdir -p /app/data \
    && printf 'globalThis.MIRABELLE_API_BASE_URL = window.location.origin;\n' > /app/static/mirabelle-config.js

EXPOSE 8080
VOLUME /app/data

LABEL org.opencontainers.image.title="Mirabelle" \
      org.opencontainers.image.description="Mirabelle recipe, wine cellar, dinner planning, and shopping app" \
      org.opencontainers.image.version=$MIRABELLE_BUILD_VERSION

ENV PORT=8080
ENV MIRABELLE_DB_PATH=/app/data/mirabelle.db
ENV MIRABELLE_WEB_ROOT=/app/static
ENV MIRABELLE_IMAGE_ROOT=/app/data/images
ENV MIRABELLE_IMAGE_MAX_EDGE=1600
ENV MIRABELLE_IMAGE_WEBP_QUALITY=82
ENV MIRABELLE_MAX_IMAGE_BYTES=12582912

CMD ["java", "-jar", "app.jar"]
