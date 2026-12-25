# ---------- Stage 1: Build Spring Boot JAR ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# ---------- Stage 2: Runtime with Java 21 + standalone yt-dlp + FFmpeg ----------
FROM eclipse-temurin:21-jre-noble
WORKDIR /app

# Install Python 3.12, FFmpeg (merging/transcoding), and curl
# Use standalone yt-dlp_linux binary (bundles Python 3.11+ so it never fails on older system Python)
RUN apt-get update && \
    apt-get install -y --no-install-recommends python3 ffmpeg curl ca-certificates && \
    curl -L https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp_linux -o /usr/local/bin/yt-dlp && \
    chmod a+rx /usr/local/bin/yt-dlp && \
    rm -rf /var/lib/apt/lists/*

# Directory for persistent H2 DB (when using default zero-config DB)
RUN mkdir -p /app/data

COPY --from=build /build/target/*.jar app.jar

ENV SPRING_PROFILES_ACTIVE=prod
ENV PORT=8080
ENV YTDLP_PATH=yt-dlp
ENV DATA_DIR=/app/data

EXPOSE 8080

# Tuned memory flags for free-tier 512MB containers
ENTRYPOINT ["sh", "-c", "java -Xmx384m -XX:+UseSerialGC -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
