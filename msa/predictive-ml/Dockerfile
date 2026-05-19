# Copyright © 2016-2026 The Thingsboard Authors
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0

FROM python:3.11-slim AS builder

WORKDIR /build
COPY requirements.txt .
RUN pip wheel --no-cache-dir --wheel-dir /wheels -r requirements.txt

FROM python:3.11-slim

RUN set -eux; \
    if [ -f /etc/apt/sources.list ]; then sed -i 's|http://|https://|g' /etc/apt/sources.list; fi; \
    find /etc/apt/sources.list.d -type f -name '*.sources' -exec sed -i 's|http://|https://|g' {} +; \
    echo 'Acquire::https::Verify-Peer "false"; Acquire::https::Verify-Host "false";' >/etc/apt/apt.conf.d/98insecure; \
    apt-get update; \
    apt-get install -y --no-install-recommends ca-certificates; \
    rm /etc/apt/apt.conf.d/98insecure; \
    apt-get update; \
    apt-get install -y --no-install-recommends curl; \
    apt-get clean; \
    rm -rf /var/lib/apt/lists/*; \
    groupadd -r tb && useradd -r -g tb -d /app -s /sbin/nologin tb \
    && mkdir -p /app /data/models \
    && chown -R tb:tb /app /data

COPY --from=builder /wheels /wheels
COPY requirements.txt /app/
RUN pip install --no-cache-dir --no-index --find-links=/wheels -r /app/requirements.txt \
    && rm -rf /wheels

WORKDIR /app
COPY app /app/app

ENV MODELS_DIR=/data/models \
    PORT=8082 \
    AUTH_TOKEN=change-me

USER tb
EXPOSE 8082
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s CMD curl -fsS http://localhost:8082/healthz || exit 1
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8082"]
