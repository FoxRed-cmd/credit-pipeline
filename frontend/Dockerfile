FROM docker.io/library/node:24-bookworm-slim

# openapi-generator-cli запускает JVM- jar, поэтому в образе нужен JRE.
RUN apt-get update \
    && apt-get install -y --no-install-recommends default-jre-headless \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY api /api
COPY frontend/ .

RUN npm run gen:api

EXPOSE 5173

CMD ["npm", "run", "dev"]
