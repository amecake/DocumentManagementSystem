# SWEN3-DMS To Dos

## Sprint 1: Project-Setup, REST API, DAL (with Mapping)

- [x] 1. Java/C# Project Setup
- [x] 2. Remote Repository setup - all team members are able to commit/push
- [x] 3. REST Server created - Endopints defined by the team (code-first)
- [x] 4. ORM is integrated to persist the entities on the PostgreSQL database, use the repository pattern
- [x] 5. Show correct function with unit-tests, mock out the “production” database
- [x] 6. Initial docker-compose.yml, used to run the REST-server & database inside containers
- [x] 7. Implement your additional use-case in your project (this must contain additional entities)

## Sprint 2

Fixes from the Sprint 1 code review:

- [x] Login/logout and token handling (`/api/users`, `/api/sessions`)
- [x] Unknown URLs return 404, bad requests (e.g. upload without file) return 400
- [x] `DocumentService` no longer takes a `MultipartFile`, input validation is in the controller
- [x] 201 with `Location` header, 204 for empty results, `ResponseEntity` in the controller
- [x] Search via `GET /api/documents?q=` instead of `/search`
- [x] Tags: blank names rejected, names normalised, 409 for duplicates, remove endpoint,
      one-directional relation, `equals`/`hashCode` on `TagEntity`
- [x] Length limits (255 / 50) checked in the API → 400

Sprint 2 tasks:

- [x] Webserver (nginx) integrated
- [x] Web UI incl. user-input validation
- [x] Dashboard and detail pages served by the webserver
- [x] Web page talks to the REST server
- [x] docker-compose.yml runs the UI in its own container

## Sprint 3

- [x] RabbitMQ runs in its own container (docker-compose.yml)
- [x] Queues integrated into the REST server
- [x] On upload the REST server sends a message to RabbitMQ
- [x] The message is processed by an "empty" OCR worker (own container, only logs it)
- [x] Failure handling: if RabbitMQ is down the upload still works, the error is logged
- [x] Logging when a message is sent / received / fails

## Sprint 4: Worker Services (OCR, MinIO, ELK)

- [x] MinIO runs in its own container (docker-compose.yml)
- [x] REST server stores the uploaded PDF in MinIO (`FileStorage` / `MinioFileStorage`)
- [x] The stored PDF can be downloaded again (`GET /api/documents/{id}/content`)
- [x] OCR worker fetches the PDF from MinIO and runs Ghostscript + Tesseract (`paperless-worker`)
- [x] Elasticsearch (and Kibana) run in their own containers (docker-compose.yml)
- [x] Indexing worker stores the OCR text in Elasticsearch (`paperless-indexer`)
- [x] Full-text search over Elasticsearch (searching "Hello" finds HelloWorld.pdf)

## Sprint 5: Generative AI, smartphone app

- [x] docker-compose.yml has the GenAI service (`paperless-genai`), the API key comes from the environment (`GEMINI_API_KEY`)
- [x] New GenAI worker: sends the OCR text to Google Gemini and gets a summary back (`paperless-genai`)
- [x] The REST server stores the summary and its status in the database (`summary`, `summaryStatus`)
- [x] The web UI shows the summary on the detail page
- [x] Logging at the critical positions (message received, Gemini call, retry, result stored)
- [x] Exceptions and API failures are handled (retry, status `FAILED`, the document never stays `PENDING`)
- [x] Smartphone app generated with an AI coding tool: installable web app (PWA) in `paperless-webui`, opened in the phone browser and added to the home screen
- [ ] Flutter app (`paperless-app`): the code is there, but it was not built or tested yet (needs `flutter create`, see its README)

## REST server (`paperless-rest`)

Java 25, Spring Boot 3.5, PostgreSQL, MinIO, Elasticsearch.

### Authentication

All `/api/documents` endpoints need a token. Register, log in and send the token as
`Authorization: Bearer <accessToken>`.

| Method | Path | Description |
|---|---|---|
| POST | `/api/users` | Create a user (body: `username`, `email`, `password`) → 201 |
| POST | `/api/sessions` | Log in (body: `username`, `password`) → token |
| DELETE | `/api/sessions/current` | Log out: revoke the current token → 204 |
| GET | `/api/users/me` | The logged-in user |

### Documents

| Method | Path | Description |
|---|---|---|
| POST | `/api/documents` (multipart: `file`, optional `title`) | Upload a PDF, it is stored in MinIO → 201 + `Location`, 415 if the file is not a PDF, 503 if MinIO is not reachable |
| GET | `/api/documents` | List all documents incl. their tags, `ocrStatus`, `summary` and `summaryStatus` (204 if there are none) |
| GET | `/api/documents?q=` | Full-text search over the OCR text (fuzzy and prefix match, best match first, 204 if nothing matches) |
| GET | `/api/documents/{id}` | Get one document |
| GET | `/api/documents/{id}/content` | Download the stored PDF → 200, 404 if the document has no stored file, 503 if MinIO is not reachable |
| PUT | `/api/documents/{id}` | Update the title |
| DELETE | `/api/documents/{id}` | Delete a document and its file in MinIO |
| POST | `/api/documents/{id}/tags` (body: `{"name": "..."}`) | Add a tag → 201, 409 if the document already has it |
| GET | `/api/documents/{id}/tags` | List tags (204 if there are none) |
| DELETE | `/api/documents/{id}/tags/{name}` | Remove a tag → 204 |

Tag names are trimmed and lower-cased, so `Finance` and ` finance ` are the same tag.
Tag names must not contain `/` or `\`.

## File storage (MinIO)

The PDF itself is not stored in PostgreSQL. The database only keeps the metadata and the object key
(`storage_key`), the file lives in the MinIO bucket `documents`.

```
POST /api/documents -> FileStorage.store (MinIO, object key = random UUID) -> DocumentRepository.save -> queue
```

- `storage/FileStorage` is the interface used by the service layer, `MinioFileStorage` is the MinIO
  implementation (`MinioConfig` creates the `MinioClient`). The bucket is created on first use.
- Order on upload: file first, then database row. If saving the row fails, the file is removed again.
  If MinIO is not reachable nothing is saved and the API answers 503.
- Order on delete: the database row is deleted first, then the file. If MinIO fails here the error is
  only logged (the database is the source of truth), the file stays orphaned in the bucket.
- Documents uploaded before sprint 4 have no stored file (`storage_key` is empty), their download returns 404.

| Environment variable | Default | Description |
|---|---|---|
| `MINIO_ENDPOINT` | `http://localhost:9000` | S3 API of MinIO |
| `MINIO_USER` | `paperless` | Access key |
| `MINIO_PASSWORD` | `paperless123` | Secret key (MinIO needs at least 8 characters) |
| `MINIO_BUCKET` | `documents` | Bucket for the PDFs |

MinIO console: http://localhost:9001 (`paperless` / `paperless123`)

## Queues (RabbitMQ)

```
POST /api/documents -> paperless-rest -> default exchange -> queue "paperless.ocr" -> paperless-worker (OCR)

paperless-worker -> fanout exchange "paperless.ocr.result" -> queue "paperless.status"  -> paperless-rest (ocrStatus, ocr_text)
                                                           -> queue "paperless.index"   -> paperless-indexer (Elasticsearch)
                                                           -> queue "paperless.summary" -> paperless-genai (Gemini)

paperless-genai -> default exchange -> queue "paperless.summary.result" -> paperless-rest (summary, summaryStatus)
```

The REST server sends the `DocumentUploadedEvent` through the default exchange straight to the queue
`paperless.ocr` (the queue name is the routing key). The OCR result has three consumers that all need
every message, so the worker sends it to a fanout exchange and each consumer has its own queue.
Every participant declares the exchange, the queues and the bindings itself (declaring is idempotent),
so no result is lost when the worker is faster than a consumer.

- `paperless-rest` (`messaging/`): `DocumentUploadedPublisher` (implements `DocumentEventPublisher`)
  sends a `DocumentUploadedEvent` after the document is saved (`DocumentServiceImpl.upload`).
  The event contains `documentId`, `title`, `filename` and `storageKey` (the object key in MinIO),
  so that the worker can fetch the PDF.
  If RabbitMQ is not reachable the error is logged and the upload still returns 201 (deliberate decision:
  the document is stored, but this one message is lost; there is no retry yet).
- `OcrResultListener` (REST) receives the `OcrResultEvent` from `paperless.status` and calls
  `DocumentService.applyOcrResult`.
- `SummaryResultListener` (REST) receives the `SummaryResultEvent` from `paperless.summary.result` and calls
  `DocumentService.applySummaryResult`.
- `ocrStatus` of a document: `PENDING` when the message was sent, `FAILED` when RabbitMQ could not be
  reached or the OCR failed, `DONE` when the OCR text was stored. Documents from before this column
  existed have no status.
- A message that cannot be processed is not put back into the queue (`default-requeue-rejected: false`),
  otherwise it would come back again and again.

RabbitMQ UI: http://localhost:15672 (`paperless` / `paperless`)

## OCR worker (`paperless-worker`)

The worker only does the OCR, it does not index anything.

1. `DocumentUploadedListener` receives the `DocumentUploadedEvent` from `paperless.ocr`.
2. `OcrService` downloads the PDF from MinIO with the `storageKey` of the event (`MinioDocumentStorage`).
3. `GhostscriptTesseractEngine`: Ghostscript renders every page to a PNG (`gs -dSAFER -sDEVICE=png16m`),
   Tesseract reads the text of each page. Both are started as external programs (`ProcessCommandRunner`)
   and are installed in the Docker image.
4. The worker publishes an `OcrResultEvent` (`documentId`, `status` = `DONE` / `FAILED`, `text`, `error`)
   to the exchange `paperless.ocr.result`. There is always a result, also when the OCR fails
   (MinIO not reachable, invalid PDF, Tesseract error), so the document never stays `PENDING` forever.

| Environment variable | Default | Description |
|---|---|---|
| `RABBITMQ_HOST` / `RABBITMQ_USER` / `RABBITMQ_PASSWORD` | `localhost` / `paperless` / `paperless` | RabbitMQ |
| `MINIO_ENDPOINT` / `MINIO_USER` / `MINIO_PASSWORD` / `MINIO_BUCKET` | see above | MinIO |
| `OCR_LANGUAGES` | `eng+deu` | Tesseract languages |
| `OCR_DPI` | `300` | Resolution of the page images |
| `OCR_TIMEOUT_SECONDS` | `120` | Time limit for each Ghostscript / Tesseract call |

Check it: upload a PDF, then `docker compose logs paperless-worker` shows
`Published OCR result for document ... (status=DONE)`.

## Search (Elasticsearch + `paperless-indexer`)

The database stays the source of truth, Elasticsearch only holds a search view of the OCR text
(Elasticsearch 9.4.1, single node, accessed with the official Java client 9.4.1).

- `paperless-indexer` (own container) receives the `OcrResultEvent` from `paperless.index`. For `DONE`
  results with text it stores `{ "id": <documentId>, "content": <OCR text> }` in the index `documents`
  (mapping: `id` = keyword, `content` = text). The document id is the Elasticsearch id, so indexing a
  document again replaces the old entry. The index is created on first use. If Elasticsearch is not
  available the indexer tries again (5 attempts, 2 s waiting time, doubled each time).
- `GET /api/documents?q=term` (`ElasticsearchDocumentSearch`) asks Elasticsearch for a fuzzy match
  (`match` with `fuzziness: AUTO`, finds "Helo") or a prefix match (`match_bool_prefix`, finds "Hel" for
  "Hello") on `content`, loads the found documents from the database and returns them best match first.
  If Elasticsearch cannot be reached the search falls back to the titles and logs a warning.
- Deleting a document does not remove it from the index. The search ignores ids that no longer exist
  in the database.

| Environment variable | Default | Description |
|---|---|---|
| `ELASTICSEARCH_URL` | `http://localhost:9200` | Elasticsearch (REST server and indexer) |
| `ELASTICSEARCH_INDEX` | `documents` | Name of the index |

Kibana (Dev Tools, e.g. `GET /documents/_search`): http://localhost:5601

## Summary (GenAI worker `paperless-genai`)

The worker sends the OCR text to Google Gemini and returns a short summary. It has no web server, it only
reads and writes queues.

1. `OcrResultListener` receives the `OcrResultEvent` from the queue `paperless.summary`.
2. `SummaryService` skips results without text (OCR failed or nothing found), the REST server does not expect
   a summary for them.
3. `GeminiSummarizer` calls `POST /v1beta/models/{model}:generateContent` of the Gemini API with the text
   (cut to `GEMINI_MAX_CHARS` characters) and a prompt that asks for at most five sentences in the language
   of the document.
4. The worker publishes a `SummaryResultEvent` (`documentId`, `status` = `DONE` / `FAILED`, `summary`, `error`)
   to the queue `paperless.summary.result`. The REST server stores it.

Failure handling:

- Rate limits (429), server errors (5xx) and network errors are tried again (3 attempts, 5 s and 10 s waiting time,
  30 s time limit for each call). Other errors (e.g. 400 for an invalid key, a blocked answer, an answer without
  text) are not tried again.
- If it still fails, or if `GEMINI_API_KEY` is missing, the worker sends status `FAILED` with the reason.
  The REST server then sets `summaryStatus` to `FAILED`, the details are in `docker compose logs paperless-genai`.
- `summaryStatus` of a document: `PENDING` as soon as the OCR text is stored, then `DONE` or `FAILED`.
  Documents without OCR text have no summary status.

The API key is never part of the repository. Copy `.env.example` to `.env` (ignored by git) and enter the key
from https://aistudio.google.com/apikey, `docker compose` reads it from there.

| Environment variable | Default | Description |
|---|---|---|
| `GEMINI_API_KEY` | (empty) | API key, without it every summary is `FAILED` |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` | Model. The preview models can be overloaded (503); the list of the models of your key: `GET /v1beta/models` |
| `GEMINI_MAX_CHARS` | `100000` | Maximum number of characters sent to Gemini |
| `GEMINI_MAX_ATTEMPTS` | `3` | Attempts per summary |
| `GEMINI_RETRY_DELAY_MS` | `5000` | Waiting time before the second attempt (doubled for the third) |

Check it: upload a PDF, then `docker compose logs paperless-genai` shows `Published summary result for document ... (status=DONE)`
and the detail page shows the summary after a few seconds (reload the page).

## Web UI (`paperless-webui`)

Static HTML/CSS/JS, served by nginx.

| Page | Description |
|---|---|
| `/` (`index.html`) | Login and registration |
| `dashboard.html` | List documents, upload new ones, filter by tag |
| `detail.html` | View/edit a document's title, OCR status and summary, manage its tags, delete it |


The UI talks to the REST server directly from the browser (`http://localhost:8080/api`).
Login stores the JWT in `localStorage` and sends it as `Authorization: Bearer <token>`
on every subsequent request.

Open: http://localhost/

## Smartphone app

### Installable web app (PWA, `paperless-webui`)

The web UI is also the smartphone app: `manifest.webmanifest`, the icon `icon.svg` and the service worker `sw.js`
make it installable (the pages load them through `api.js`). It was written with an AI coding tool and uses the
same pages as the web UI, so login, upload, search, tags and the summary work the same way.
The browser always asks the REST server, the service worker never caches `/api/` (only the pages themselves,
so the app opens even when the server is slow).

1. Start the system with `docker compose up --build` on the computer.
2. Phone and computer must be in the same Wi-Fi. Find the IP address of the computer (`ipconfig`, e.g. `192.168.0.10`)
   and allow port 80 in the firewall.
3. Open `http://192.168.0.10/` in the browser of the phone and log in.
4. Browser menu: "Add to Home screen" / "Install app". The app then starts without the address bar.

Limits: service workers only run on `https` or `localhost`. Through the plain `http://<IP>/` address of the
computer the page works and can be added to the home screen as a shortcut, but there is no offline cache.
The icon is an SVG, some browsers want PNG icons for the full install prompt.

### Flutter app (`paperless-app`)

A very small Flutter app (login, document list, search, detail with summary). The code is written, but it was not
built or run on a device yet. Setup and start: see [paperless-app/README.md](paperless-app/README.md).

### Example

```bash
curl -X POST localhost:8080/api/users -H 'Content-Type: application/json' \
     -d '{"username":"jarod","email":"jarod@example.com","password":"secret123"}'
TOKEN=$(curl -s -X POST localhost:8080/api/sessions -H 'Content-Type: application/json' \
     -d '{"username":"jarod","password":"secret123"}' | jq -r .accessToken)
curl -H "Authorization: Bearer $TOKEN" -F "file=@HelloWorld.pdf" localhost:8080/api/documents
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/documents/1/content -o back.pdf
curl -H "Authorization: Bearer $TOKEN" "localhost:8080/api/documents?q=Hello"
```

Swagger UI: http://localhost:8080/swagger-ui.html (use **Authorize** to paste the token)

### Run tests

```bash
cd paperless-rest
./mvnw test
```

Coverage report: `paperless-rest/target/site/jacoco/index.html`

Workers and indexer:

```bash
cd paperless-worker   # or paperless-indexer, paperless-genai
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-25 mvn test
```

No unit test needs a running RabbitMQ, MinIO, Ghostscript, Tesseract, Elasticsearch or the Gemini API: the messaging
classes and the file storage are tested with mocks, the OCR engine with a fake command runner, the Gemini calls
with a mocked HTTP server, and the Elasticsearch classes run the real Java client against a small fake HTTP server.

### Run with Docker

```bash
cp .env.example .env     # then enter your GEMINI_API_KEY
docker compose up --build
```

Starts the database, RabbitMQ, MinIO, Elasticsearch, Kibana, REST server, OCR worker, indexer, GenAI worker and web UI
together. Elasticsearch needs about a minute to become healthy, the indexer waits for it.

- Web UI: http://localhost/
- REST API / Swagger: http://localhost:8080/swagger-ui.html
- RabbitMQ management: http://localhost:15672
- MinIO console: http://localhost:9001
- Elasticsearch: http://localhost:9200
- Kibana: http://localhost:5601

Try it: upload `HelloWorld.pdf` in the web UI, wait until its OCR status is `DONE`, then search for `Hello`.
A few seconds later the summary appears on the detail page.

Set `JWT_SECRET` for anything other than local development.

### Run locally

Needs a PostgreSQL database `paperless` (user/password `paperless`) on port 5432,
or set `DB_URL`, `DB_USER`, `DB_PASSWORD`. For the queues, the file storage and the search, start RabbitMQ,
MinIO and Elasticsearch with `docker compose up -d rabbitmq minio elasticsearch` (or set `RABBITMQ_HOST`,
`RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `MINIO_ENDPOINT`, `MINIO_USER`, `MINIO_PASSWORD`, `MINIO_BUCKET` and
`ELASTICSEARCH_URL`).

```bash
cd paperless-rest
./mvnw spring-boot:run
```
