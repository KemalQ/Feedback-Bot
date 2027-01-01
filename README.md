# Feedback Bot

Telegram bot for collecting workplace feedback, analyzing it with Groq, and forwarding it to Google Sheets and Trello. The repository contains the Telegram dispatcher, feedback processing node, admin REST service, and PostgreSQL migrations.

## Privacy

The bot does not include a Telegram account identifier in staff-facing feedback responses, the Admin API DTO, Google Sheets, or Trello. Feedback records are linked to an internal application user in PostgreSQL, and `app_user` stores the Telegram user ID. Database administrators can therefore link a record to that internal account. Feedback ID is a reference for asking an administrator to review one record; sharing it identifies the specific feedback. Avoid entering names or other identifying details in feedback text unless needed.

Logs exclude feedback text, voice transcripts, Telegram IDs, invite tokens, callback payloads, and webhook URLs. PostgreSQL, Google Sheets, Trello, and Groq are separate data stores/processors; limit access to each to the people who need it.

## Requirements

- Docker Engine with Docker Compose v2
- Public HTTPS endpoint for Telegram webhook requests, reverse proxied to `127.0.0.1:8084`
- Telegram bot token and username
- Groq API key
- Google service account JSON with access to a Google spreadsheet
- Trello API key, token, and target list ID
- PostgreSQL and RabbitMQ credentials
- A random JWT secret of at least 32 characters
- A random Telegram webhook secret token (1–256 characters, using Telegram's allowed characters)

Keep credentials outside Git. Do not commit a service-account JSON file or secret values. Provide the Google credentials file through `GOOGLE_CREDENTIALS_FILE`; Compose mounts it read-only inside `node`.

## Configure and start

Set the variables in the shell that will run Compose. PowerShell example (replace every placeholder with your own value):

```powershell
$env:POSTGRES_DB = 'feedbackbot'
$env:POSTGRES_USER = '<database-user>'
$env:POSTGRES_PASSWORD = '<strong-database-password>'
$env:RABBITMQ_USER = '<rabbitmq-user>'
$env:RABBITMQ_PASSWORD = '<strong-rabbitmq-password>'
$env:JWT_SECRET = '<random-value-at-least-32-characters>'
$env:BOT_USERNAME = '<telegram-bot-username>'
$env:BOT_TOKEN = '<telegram-bot-token>'
$env:BOT_WEBHOOK_URI = 'https://<public-host>/webhook'
$env:BOT_WEBHOOK_SECRET = '<random-telegram-webhook-secret>'
$env:GROQ_API_KEY = '<groq-api-key>'
$env:GOOGLE_SHEETS_ID = '<spreadsheet-id>'
$env:GOOGLE_CREDENTIALS_FILE = 'C:/secure/path/google-service-account.json'
$env:TRELLO_API_KEY = '<trello-api-key>'
$env:TRELLO_TOKEN = '<trello-token>'
$env:TRELLO_LIST_ID = '<trello-list-id>'
$env:APP_AUTH_BOOTSTRAP_TOKEN = '<one-time-random-bootstrap-token>'
docker compose up --build -d
```

The database migrations are run by `rest-service` at startup. Compose publishes PostgreSQL on `127.0.0.1:5433`, the admin API on `127.0.0.1:8086`, and the webhook receiver on `127.0.0.1:8084`. Do not expose port 8084 directly to the internet: configure a TLS reverse proxy on the host and forward only `POST /webhook` traffic to it. For public admin API access, use an HTTPS reverse proxy as well. Keep TLS certificates and proxy configuration outside the application containers. RabbitMQ has no host-published ports.

Check service health and startup logs:

```powershell
docker compose ps
docker compose logs --tail=100 rest-service dispatcher node
```

Compose requires `BOT_WEBHOOK_SECRET` and rejects requests without the `X-Telegram-Bot-Api-Secret-Token` header Telegram supplies after `setWebhook` succeeds. When running `DispatcherService` directly from IntelliJ for local review, `BOT_WEBHOOK_SECRET` may be omitted; the dispatcher then registers the webhook without a secret and accepts requests without that header. Do not expose that mode as a public deployment. The dispatcher registers the webhook on startup using `BOT_WEBHOOK_URI` and, when configured, `BOT_WEBHOOK_SECRET`.

## Create the first administrator

The bootstrap endpoint is available only while no administrator exists and the configured bootstrap token matches. Send the request over HTTPS through the reverse proxy serving the admin API. Example with `curl`:

```bash
curl --fail-with-body -X POST 'https://<admin-host>/api/v1/auth/bootstrap' \
  -H 'Content-Type: application/json' \
  -H 'X-Bootstrap-Token: <one-time-random-bootstrap-token>' \
  --data '{"username":"admin","password":"<password-at-least-12-characters>","email":"admin@example.org"}'
```

After the bootstrap succeeds, remove `APP_AUTH_BOOTSTRAP_TOKEN` from the deployment environment and restart `rest-service`. Log in at `POST /api/v1/auth/login`; use the returned access token as `Authorization: Bearer <accessToken>`. Admin endpoints require the ADMIN role.

## Google Sheets and Trello

Share the target spreadsheet with the Google service account email and set `GOOGLE_SHEETS_ID`. The service appends timestamp, branch, role, sentiment, criticality, suggested resolution, feedback text, and Feedback ID in column H. Keep column H available for the idempotency key. Restrict spreadsheet permissions to the intended administrators. Google credentials are loaded from the mounted file path `/run/secrets/google-service-account.json`.

Set `TRELLO_API_KEY`, `TRELLO_TOKEN`, and `TRELLO_LIST_ID` for the board list that should receive cards. Cards are created for criticality 4 or 5. Restrict access to that board because card descriptions contain feedback text.

## Voice input

Voice messages are limited by default to 120 seconds and 10 MiB. Override with `VOICE_MAX_DURATION_SECONDS` and `VOICE_MAX_SIZE_BYTES` if the deployment requires different limits. Voice is transcribed by Groq and then passed through the same text length checks as typed feedback. Invalid AI output is rejected unless sentiment is present, criticality is 1–5, and the resolution is non-empty and at most 100 characters; the prompt asks for a resolution in the feedback language.

## Database migrations and backup

Flyway migrations V1–V10 run automatically on a new database and on startup against an existing database. Do not edit an already-applied migration; add a new versioned migration instead. The local database volume is named `postgres_data`.

AI analysis, Google Sheets, and Trello deliveries are tracked separately on each feedback record. If AI is unavailable, the original feedback stays in PostgreSQL and the user receives its Feedback ID; analysis retries once per configured delay (60 seconds by default), up to five attempts. Sheets and Trello use the same delay and attempt limit. Terminal states are `ANALYZED`, `DELIVERED`, `NOT_REQUIRED`, or `RETRY_EXHAUSTED`; inspect each status and attempt count in the admin feedback response. Sheets stores Feedback ID in column H and Trello titles include a Feedback ID marker so a retry can detect an already-created item after a lost response. Keep one `node` replica to avoid concurrent check-then-create races in these external APIs.

Create a backup from the running Compose project:

```bash
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > feedbackbot.dump
```

Restore into a stopped or disposable database after taking a backup of its current contents:

```bash
docker compose exec -T postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' < feedbackbot.dump
```

Store backups encrypted with access limited to the service operators. Test restores on a separate database before relying on them. The commands above assume the environment variables are still set in the shell running Compose.

## Admin API

- `POST /api/v1/auth/login`, `/refresh-token`, `/logout`
- `GET /api/v1/admin/feedbacks` with filters and pagination
- `GET /api/v1/admin/feedbacks/{id}`
- `POST /api/v1/admin/feedbacks/{id}/resolve`
- Admin invite token endpoints under `/api/v1/admin/tokens`

Use HTTPS for all external API access. Do not place JWTs or bootstrap tokens in URLs, logs, shell history, or support tickets.
