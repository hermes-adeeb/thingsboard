# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
import os

from fastapi import HTTPException, Request, status

AUTH_TOKEN = os.environ.get("AUTH_TOKEN", "change-me")


async def require_bearer(request: Request) -> None:
    if request.url.path == "/healthz":
        return
    auth = request.headers.get("authorization", "")
    expected = f"Bearer {AUTH_TOKEN}"
    if auth != expected:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="invalid bearer token")
