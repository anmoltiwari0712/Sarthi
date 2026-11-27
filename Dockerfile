FROM node:22-alpine AS web
WORKDIR /build
COPY console/package*.json ./
RUN npm ci
COPY console/ ./
RUN npm run build

FROM python:3.12-slim
WORKDIR /app
COPY server/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && useradd --create-home guide
COPY server/ server/
COPY protocol/ protocol/
COPY --from=web /build/dist/ public/
USER guide
EXPOSE 8080
CMD ["uvicorn", "server.main:app", "--host", "0.0.0.0", "--port", "8080"]
