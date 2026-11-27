# U of T Study Companion

An English course workspace for U of T learners. Upload course notes and slides, ask questions grounded in those materials, and create summaries, study guides, flashcards, and practice quizzes.

## Run locally

On Windows, double-click `START_LOCAL.bat`. It builds the app, starts it on your computer, and opens the browser. The script uses Java 21 and Maven from `PATH`, or the temporary toolchain cache if present. On a new machine, install Java 21 and Maven first. Docker Compose is an optional way to run it with PostgreSQL.

To stop the background app, double-click `STOP_LOCAL.bat`.

Do not double-click `src/main/resources/static/index.html` to use the app. It is only the browser interface; the Java server provides the API and database. If opened directly, it shows a setup notice instead of a broken page.

Open <http://localhost:8080>. The local app uses an embedded persistent H2 database and local file storage on your computer. It is bound to localhost and uses a local demo account; it is designed for an individual local workspace, not multiple users sharing a server.

To enable synthesized answers and study aids, set `AI_BASE_URL`, `AI_API_KEY`, and `AI_MODEL` to an OpenAI-compatible service before starting the app. Without these settings, question answering returns matched source excerpts, and study sets use a source-based fallback. Questions and relevant retrieved passages are sent to the configured AI service.

Audio transcription uses the same provider base URL and API key, with `AI_TRANSCRIPTION_MODEL` (default `whisper-1`). The configured transcription endpoint must support `/audio/transcriptions` with `verbose_json` segment timestamps. Audio uploads are transcribed automatically when configured; otherwise they remain available with a Retry action. Video transcription extracts audio with FFmpeg; install FFmpeg locally and set `FFMPEG_PATH` to the executable when it is not on `PATH`. The Docker image includes FFmpeg.

## Current implementation

- Create and delete isolated course spaces.
- Upload PDF, PPT/PPTX, DOCX, TXT, and Markdown files. PDF page and PowerPoint slide sources are retained; DOCX and text sources use paragraph/table locations.
- Upload common audio and video formats. With a configured transcription provider, audio is transcribed into timestamped, searchable source segments; videos additionally need FFmpeg for audio extraction.
- Ask questions against indexed course text and receive matching source excerpts. Optional OpenAI-compatible generation synthesizes answers from the retrieved excerpts.
- Generate summaries and study guides, then practice in interactive flashcards and open-response quizzes. Study sets remain saved in their course.
- Delete a file or course and its indexed content.

## Production deployment baseline

The production profile disables the shared demo account, requires PostgreSQL and U of T OIDC client settings, enforces secure session cookies and CSRF tokens for API mutations, and accepts users only when the configured affiliation claim contains `student` or `faculty`. The exact issuer, client registration, redirect URI, and active-affiliation claim must be supplied by U of T IT. The app never receives or stores a user's UTORid password.

To prepare a single-host deployment behind a TLS reverse proxy, copy `.env.production.example` to `.env.production`, replace every required value with institution-approved settings, then run:

```powershell
docker compose --env-file .env.production -f compose.production.yaml up -d --build
```

Register `https://YOUR_HOST/login/oauth2/code/utoronto` as the OIDC callback URL and configure the reverse proxy to forward HTTPS requests to `127.0.0.1:8080`. The production Compose file binds the app to loopback, keeps PostgreSQL on the private Compose network, and persists database and uploaded files in Docker volumes. Backups, restore testing, TLS proxy configuration, monitoring, and managed secret storage are still required before a public launch.

The local app does not require an U of T account or a cloud host. The production profile still requires institutional OIDC, and local filesystem storage is not a shared production object store. OCR for scanned PDFs, vector embeddings, and durable external task queues are not implemented. For optional AI processing, choose a provider appropriate for your material and account for that provider receiving your questions and relevant course excerpts.

## Build and test

```powershell
mvn test
mvn spring-boot:run
```

See [PRODUCT_DESIGN.md](PRODUCT_DESIGN.md) and [TECHNICAL_DESIGN.md](TECHNICAL_DESIGN.md) for the product and architecture decisions.
