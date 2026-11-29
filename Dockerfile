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
    cmake --build build --target whisper-cli whisper-server -j 2
RUN curl -fL --retry 3 -o /tiny.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin && \
    echo "be07e048e1e599ad46341c8d2a135645097a538221678b7acdd1b1919c6e1b21  /tiny.bin" | sha256sum -c -

FROM speech AS voices
WORKDIR /voices
RUN set -eu; \
    upstream=https://huggingface.co/rhasspy/piper-voices/resolve/5ec43b186ef915a195d3ddbcfd9916e76c503c3f; \
    tamil=https://huggingface.co/ezhilkumaran/piper-tamil/resolve/5e700a5c256baee2c49198afb25add46ab4b1ae8; \
    for entry in "en-IN $upstream/en/en_US/hfc_female/medium en_US-hfc_female-medium MODEL_CARD" \
                 "hi-IN $upstream/hi/hi_IN/priyamvada/medium hi_IN-priyamvada-medium MODEL_CARD" \
                 "ta-IN $tamil ta_IN-roja-medium README.md"; do \
      set -- $entry; \
      curl -fsSL --retry 3 "$2/$3.onnx" -o "$1.onnx"; \
      curl -fsSL --retry 3 "$2/$3.onnx.json" -o "$1.onnx.json"; \
      curl -fsSL --retry 3 "$2/$4" -o "$1.MODEL_CARD"; \
    done

FROM speech AS multilingual
RUN curl -fL --retry 3 -o /small.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-small-q5_1.bin && \
    echo "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb  /small.bin" | sha256sum -c -

FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends libgomp1 libstdc++6 && rm -rf /var/lib/apt/lists/*
COPY --from=speech /src/build/bin/whisper-cli /usr/local/bin/whisper-cli
COPY --from=speech /src/build/bin/whisper-server /usr/local/bin/whisper-server
COPY --from=speech /tiny.bin /opt/sarthi/whisper.bin
COPY --from=multilingual /small.bin /opt/sarthi/whisper-small.bin
WORKDIR /app
COPY server/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && useradd --create-home guide
COPY --from=voices /voices/ /opt/sarthi/voices/
COPY server/ server/
COPY protocol/ protocol/
COPY --from=web /build/dist/ public/
USER guide
EXPOSE 8080
CMD ["uvicorn", "server.main:app", "--host", "0.0.0.0", "--port", "8080"]
