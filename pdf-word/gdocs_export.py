#!/usr/bin/env python3
"""Render converted DOCX files through Google Docs and export PDFs.

Pure Python standard library (no pip dependencies).

Required environment variables (set as GitHub Actions secrets):
  GOOGLE_CLIENT_ID
  GOOGLE_CLIENT_SECRET
  GOOGLE_REFRESH_TOKEN

For every output/*.docx:
  1. Upload it to Drive as a Google Doc (Drive converts DOCX -> Google Docs).
  2. Export the Google Doc as application/pdf into gdocs/<fixture>.pdf.
  3. Delete the Drive file (drive.file scope only touches files we created).
"""

import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

TOKEN_URL = "https://oauth2.googleapis.com/token"
DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
GDOC_MIME = "application/vnd.google-apps.document"
PDF_MIME = "application/pdf"
TRANSIENT_STATUSES = {408, 429, 500, 502, 503, 504}
MAX_ATTEMPTS = 4
TIMEOUT_SECONDS = 120


def log(message):
    print(message, flush=True)


def _read_error_body(exc):
    try:
        body = exc.read(2048)
        text = body.decode("utf-8", errors="replace").strip()
        return text[:400]
    except Exception:
        return ""


def http_request(url, method="GET", data=None, headers=None, timeout=TIMEOUT_SECONDS):
    """Perform an HTTP request with retries for transient network/HTTP errors."""
    request_headers = {"Accept": "*/*"}
    if headers:
        request_headers.update(headers)
    last_error = None
    for attempt in range(MAX_ATTEMPTS):
        request = urllib.request.Request(url, data=data, headers=request_headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                return response.read()
        except urllib.error.HTTPError as exc:
            body = _read_error_body(exc)
            if exc.code in TRANSIENT_STATUSES and attempt + 1 < MAX_ATTEMPTS:
                last_error = f"HTTP {exc.code}: {body}"
                delay = min(8, 1 * (2 ** attempt))
                log(f"gdocs: transient HTTP {exc.code}, retrying in {delay}s")
                time.sleep(delay)
                continue
            raise RuntimeError(f"HTTP {exc.code} for {method} {url}: {body or exc.reason}") from exc
        except (urllib.error.URLError, TimeoutError, OSError) as exc:
            if attempt + 1 < MAX_ATTEMPTS:
                last_error = str(exc)
                delay = min(8, 1 * (2 ** attempt))
                log(f"gdocs: network error ({exc}), retrying in {delay}s")
                time.sleep(delay)
                continue
            raise RuntimeError(f"Network error for {method} {url}: {exc}") from exc
    raise RuntimeError(f"Request failed after {MAX_ATTEMPTS} attempts: {last_error}")


def get_access_token(client_id, client_secret, refresh_token):
    payload = urllib.parse.urlencode(
        {
            "client_id": client_id,
            "client_secret": client_secret,
            "refresh_token": refresh_token,
            "grant_type": "refresh_token",
        }
    ).encode("utf-8")
    body = http_request(
        TOKEN_URL,
        method="POST",
        data=payload,
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        timeout=60,
    )
    try:
        parsed = json.loads(body.decode("utf-8"))
        token = parsed["access_token"]
    except (ValueError, KeyError, TypeError) as exc:
        raise RuntimeError(f"Token response did not contain access_token: {exc}") from exc
    log("gdocs: obtained Google OAuth access token")
    return token


def build_multipart(metadata, docx_bytes, boundary):
    parts = []
    parts.append(f"--{boundary}\r\n".encode("utf-8"))
    parts.append(b"Content-Type: application/json; charset=UTF-8\r\n\r\n")
    parts.append(json.dumps(metadata).encode("utf-8"))
    parts.append(b"\r\n")
    parts.append(f"--{boundary}\r\n".encode("utf-8"))
    parts.append(f"Content-Type: {DOCX_MIME}\r\n\r\n".encode("utf-8"))
    parts.append(docx_bytes)
    parts.append(b"\r\n")
    parts.append(f"--{boundary}--\r\n".encode("utf-8"))
    return b"".join(parts)


def upload_as_google_doc(access_token, docx_path):
    boundary = f"paperknife-{uuid.uuid4().hex}"
    metadata = {"name": docx_path.name, "mimeType": GDOC_MIME}
    body = build_multipart(metadata, docx_path.read_bytes(), boundary)
    response = http_request(
        f"{DRIVE_UPLOAD_URL}?uploadType=multipart&fields=id",
        method="POST",
        data=body,
        headers={
            "Authorization": f"Bearer {access_token}",
            "Content-Type": f"multipart/related; boundary={boundary}",
            "Content-Length": str(len(body)),
        },
    )
    try:
        parsed = json.loads(response.decode("utf-8"))
        file_id = parsed["id"]
    except (ValueError, KeyError, TypeError) as exc:
        raise RuntimeError(f"Upload response did not contain file id: {exc}") from exc
    return file_id


def export_pdf(access_token, file_id):
    return http_request(
        f"{DRIVE_FILES_URL}/{file_id}/export?mimeType={PDF_MIME}",
        method="GET",
        headers={"Authorization": f"Bearer {access_token}"},
    )


def delete_drive_file(access_token, file_id):
    http_request(
        f"{DRIVE_FILES_URL}/{file_id}",
        method="DELETE",
        headers={"Authorization": f"Bearer {access_token}"},
    )


def main():
    client_id = os.environ.get("GOOGLE_CLIENT_ID", "").strip()
    client_secret = os.environ.get("GOOGLE_CLIENT_SECRET", "").strip()
    refresh_token = os.environ.get("GOOGLE_REFRESH_TOKEN", "").strip()
    missing = [
        name
        for name, value in (
            ("GOOGLE_CLIENT_ID", client_id),
            ("GOOGLE_CLIENT_SECRET", client_secret),
            ("GOOGLE_REFRESH_TOKEN", refresh_token),
        )
        if not value
    ]
    if missing:
        log(f"gdocs: Error: missing required environment variable(s): {', '.join(missing)}")
        return 2

    output_dir = Path("output")
    gdocs_dir = Path("gdocs")
    docx_files = sorted(output_dir.glob("*.docx"))
    if not docx_files:
        log(f"gdocs: Error: no DOCX files found in {output_dir.resolve()}")
        return 1
    gdocs_dir.mkdir(parents=True, exist_ok=True)

    try:
        access_token = get_access_token(client_id, client_secret, refresh_token)
    except Exception as exc:
        log(f"gdocs: Error: failed to refresh Google OAuth token: {exc}")
        return 1

    failures = 0
    for docx_path in docx_files:
        fixture = docx_path.stem
        file_id = None
        try:
            file_id = upload_as_google_doc(access_token, docx_path)
            pdf_bytes = export_pdf(access_token, file_id)
            if not pdf_bytes.startswith(b"%PDF"):
                raise RuntimeError("export response was not a PDF document")
            out_path = gdocs_dir / f"{fixture}.pdf"
            out_path.write_bytes(pdf_bytes)
            log(f"gdocs: {fixture}.docx -> {fixture}.pdf ({len(pdf_bytes)} bytes)")
        except Exception as exc:
            failures += 1
            log(f"gdocs: Error: {fixture}: {exc}")
        finally:
            if file_id:
                try:
                    delete_drive_file(access_token, file_id)
                except Exception as exc:
                    log(f"gdocs: warning: failed to delete Drive file for {fixture}: {exc}")
    if failures:
        log(f"gdocs: {failures} fixture(s) failed")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
