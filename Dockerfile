FROM node:22-alpine AS web
WORKDIR /build
COPY console/package*.json ./
RUN npm ci
COPY console/ ./
RUN npm run build

FROM debian:bookworm-slim AS speech
RUN apt-get update && apt-get install -y --no-install-recommends cmake g++ make curl ca-certificates
RUN apt-get install -y --no-install-recommends git
WORKDIR /src
RUN curl -fsSL --retry 3 https://codeload.github.com/ggml-org/whisper.cpp/tar.gz/refs/tags/v1.7.6 | tar -xz --strip-components=1 && \
    cmake -B build -DBUILD_SHARED_LIBS=OFF -DGGML_NATIVE=OFF -DWHISPER_BUILD_TESTS=OFF -DGGML_OPENMP=OFF && \
    cmake --build build --target whisper-cli -j 2
RUN curl -fL --retry 3 -o /tiny.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin && \
    echo "be07e048e1e599ad46341c8d2a135645097a538221678b7acdd1b1919c6e1b21  /tiny.bin" | sha256sum -c -

FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends espeak-ng libstdc++6 && rm -rf /var/lib/apt/lists/*
COPY --from=speech /src/build/bin/whisper-cli /usr/local/bin/whisper-cli
COPY --from=speech /tiny.bin /opt/sarthi/whisper.bin
WORKDIR /app
COPY server/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && useradd --create-home guide
COPY server/ server/
COPY protocol/ protocol/
COPY --from=web /build/dist/ public/
USER guide
EXPOSE 8080
CMD ["uvicorn", "server.main:app", "--host", "0.0.0.0", "--port", "8080"]
