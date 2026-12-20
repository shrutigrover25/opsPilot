# opsPilot

opsPilot is an MVP incident-investigation platform built with Java and Spring Boot. It ingests application logs, groups recurring errors, retrieves relevant Java source and troubleshooting runbooks, and sends evidence to an optional LLM for structured analysis.

## Features

- Batched log ingestion through `POST /api/v1/logs`
- Stack-trace parsing and fingerprint-based incident grouping
- PostgreSQL persistence for incidents, occurrences, analyses, source, runbooks, actions, and tickets
- Java source indexing with JavaParser/JGit
- Code and runbook retrieval using embeddings and PostgreSQL pgvector
- Structured incident analysis through Ollama or OpenAI with Spring AI
- Slack and Telegram alert support
- Runbook text/PDF upload and search
- Tool and bounded agent-loop APIs
- GitHub Issues ticket-provider support
- Human approve/reject workflows for actions
- React/Vite dashboard foundation

## Architecture

```text
Application logs
  -> Logback appender / REST ingest
  -> Stack-trace parser and incident grouping
  -> PostgreSQL incident and occurrence records
  -> Source/runbook retrieval
  -> pgvector similarity search
  -> Optional Ollama/OpenAI analysis
  -> Dashboard, alerts, and approval/ticket workflows
```

The backend and demo application are Maven modules in a modular-monolith repository. PostgreSQL/pgvector is the shared data and vector store.

## Repository layout

- `opspilot-server/` — Spring Boot backend
- `demo-shop/` — buggy sample application and log appender
- `opspilot-ui/` — React/Vite dashboard
- `docker-compose.yml` — local PostgreSQL/pgvector, backend, demo, and optional Ollama services

## Prerequisites

- Java 17+
- Maven 3.9+
- Docker or another Docker-compatible runtime for containers/Testcontainers
- Node.js/npm for the React dashboard
- Ollama or an OpenAI API key if AI analysis is enabled

## Quick start

Copy the environment template:

```bash
cp .env.example .env
```

Start PostgreSQL/pgvector and the applications:

```bash
docker compose --profile ollama up --build
```

The backend is served on `http://localhost:8080` and demo-shop on `http://localhost:8081`.

Swagger UI:

```text
http://localhost:8080/swagger-ui.html
```

To run with OpenAI instead of Ollama:

```bash
AI_PROVIDER=openai OPENAI_API_KEY=your-key docker compose up --build
```

## Configuration

Important variables:

| Variable | Purpose |
|---|---|
| `AI_PROVIDER` | `ollama`, `openai`, or `none` |
| `OPS_PILOT_API_KEY` | API key sent by log shippers |
| `OPENAI_API_KEY` | OpenAI credentials |
| `GITHUB_TOKEN` | GitHub token for the Issues provider |
| `GITHUB_REPOSITORY` | GitHub repository in `owner/repository` format |
| `SLACK_WEBHOOK_URL` | Optional Slack webhook |
| `TELEGRAM_BOT_TOKEN` | Optional Telegram bot token |
| `TELEGRAM_CHAT_ID` | Optional Telegram chat ID |

Do not commit real credentials. [`.env.example`](.env.example) contains placeholders only.

## Main APIs

| API | Purpose |
|---|---|
| `POST /api/v1/logs` | Ingest a batch of application log events |
| `GET /api/v1/incidents` | List incidents |
| `GET /api/v1/incidents/{id}` | Retrieve incident detail |
| `POST /api/v1/services/{service}/index` | Index service source |
| `POST /api/v1/runbooks` | Upload text runbook content |
| `POST /api/v1/runbooks/pdf` | Upload a PDF runbook |
| `GET /api/v1/runbooks/search?query=...` | Search runbooks |
| `GET /api/v1/tools` | List registered tools |
| `POST /api/v1/tools/{name}` | Execute a tool |
| `POST /api/v1/agent/run` | Run the bounded AI tool loop |
| `POST /api/v1/tickets` | Create a ticket through the configured provider |
| `POST /api/v1/actions/request` | Request an action |
| `POST /api/v1/actions/{id}/approve` | Approve an action |
| `POST /api/v1/actions/{id}/reject` | Reject an action |

Example log request:

```json
[
  {
    "service": "payment-service",
    "timestamp": "2026-12-21T10:00:00Z",
    "level": "ERROR",
    "logger": "com.example.payment.PaymentService",
    "message": "Payment failed",
    "stackTrace": "java.lang.NullPointerException: customer address is null\n\tat com.example.payment.PaymentService.authorize(PaymentService.java:42)"
  }
]
```

Send it with `X-Api-Key: <OPS_PILOT_API_KEY>`.

## React dashboard

```bash
cd opspilot-ui
npm ci
npm run dev
```

The Vite development server proxies `/api` to `http://localhost:8080`. Build it with:

```bash
npm run build
```

## Build and tests

```bash
mvn clean compile
mvn test
```

Integration tests use Testcontainers and require Docker. React dependencies and build artifacts are not committed.

## Current limitations

This repository is an MVP, not a production or fully autonomous remediation system:

- PDF support extracts text and does not guarantee OCR support for scanned PDFs.
- Runbook/source chunking and retrieval should be tuned and tested for production quality.
- The agent loop is bounded and parses model tool decisions; it is not a production-grade native tool-calling/security boundary.
- GitHub Issues provider support requires valid credentials and repository access.
- Authentication, authorization, audit identity, production secret management, and complete UI workflows require further work.
- Sensitive actions require appropriate policy, validation, and human approval before deployment.

## License

Choose and add a license before distributing or publishing the project.
