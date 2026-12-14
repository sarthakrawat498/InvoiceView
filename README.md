# InvoiceView: Sarthak

## The problem

Accounts teams spend time copying data from inconsistent supplier invoices into payment systems. Manual re-entry is slow and creates avoidable risks, including incorrect amounts and duplicate payments. InvoiceView extracts invoice data into an editable review screen, then applies transparent validation and duplicate checks so a clerk can see what is consistent and what needs attention.

InvoiceView assists review; it does not authorise payment.

The remaining council questions and working answers are documented in [Questions & Assumptions](docs/QUESTIONS_AND_ASSUMPTIONS.md).

## Assumptions I made

- Public deployments are for synthetic or anonymized invoices only.
- Supported inputs are PDF, PNG, JPG/JPEG, and WebP.
- A batch contains at most five files; a PDF contains at most twelve pages; each file is at most 15 MB.
- Each file is an independent unit of work. A failed invoice is returned as `FAILED` and can be retried without discarding successful files in the same batch.
- Original documents are retained in the private Neon `invoices` object-storage bucket so clerks can compare source and extraction. Access is issued through short-lived signed URLs.
- Structured results are retained so historical duplicate checks work.
- Indian numeric dates are interpreted as `DD/MM/YYYY` during extraction and stored as ISO dates.
- INR is used when a rupee symbol is present without an explicit currency code.
- A tolerance of ₹0.02 is allowed in arithmetic checks to accommodate printed rounding.
- A clerk must compare extracted results with the source before payment.

## How to run it

The repository contains:

- `backend`: Spring Boot 4.2, Spring AI 2.1, Spring Data JPA, Flyway, PDFBox, and PostgreSQL.
- `frontend`: React, TypeScript, and Vite.
- `docs`: product questions and the verification log.

Current delivery status is tracked in [Delivery Roadmap](docs/ROADMAP.md).

### System architecture

```mermaid
flowchart LR
    Clerk[Accounts clerk] -->|HTTPS| UI[React review UI]
    UI -->|Multipart upload / JSON corrections| API[Spring Boot API]

    subgraph Backend[Trusted backend boundary]
        API --> Guard[File signature, size and page checks]
        Guard --> Prep[PDFBox text extraction / scan rendering]
        API --> Checks[Date, GSTIN, arithmetic and duplicate checks]
        Checks --> Tx[Per-invoice database transaction]
        API --> Signer[Short-lived document URL signer]
    end

    Prep -->|Extracted text or scan-page images| AI[Spring AI]
    AI -->|Server-side API key| OpenRouter[OpenRouter model]
    API -->|Private object operations| Storage[(Neon Object Storage)]
    Tx --> Database[(Neon PostgreSQL)]
    Signer --> Storage
    Signer -->|10-minute signed URL| UI

    Secrets[Deployment secret store] -.-> API
    Secrets -.-> AI
    Secrets -.-> Storage
```

### Per-invoice data flow

```mermaid
sequenceDiagram
    actor Clerk
    participant UI as React UI
    participant API as Spring Boot
    participant S3 as Private storage
    participant Local as Local document checks
    participant LLM as OpenRouter
    participant DB as PostgreSQL

    Clerk->>UI: Select up to five invoices
    UI->>API: POST multipart batch
    loop Each invoice independently
        API->>Local: Verify magic bytes, size and PDF page count
        API->>S3: Store original under generated object key
        API->>Local: Extract digital text or render scan-like pages
        API->>LLM: Send constrained text/images and JSON schema
        LLM-->>API: Candidate structured fields
        API->>Local: Normalize and run deterministic checks
        API->>DB: Lock duplicate identity and commit invoice graph
        alt Any stage fails
            API->>S3: Delete uploaded object as compensation
            API->>DB: Record retryable FAILED result
        end
    end
    API-->>UI: Ordered success/failure results
    Clerk->>UI: Compare source and correct fields
    UI->>API: PUT corrections
    API->>DB: Revalidate, recheck duplicates and commit
```

The deployment threat model and checklist are in [Security & Deployment](docs/SECURITY.md). CORS restricts browser origins but is not authentication.

The backend extracts text locally from digital PDF pages and sends only text-sparse/scanned pages as 150-DPI grayscale images. It then submits a constrained request through Spring AI's OpenAI-compatible client, with OpenRouter configured as the base API. Results are mapped into a canonical relational model, checked locally for dates, GSTIN checksum, arithmetic and duplicates, and returned to the review UI. Free-tier model calls run one at a time by default for reliability; concurrency remains configurable.

Each invoice completes independently. Object upload and AI extraction happen before a short database transaction. A successful response is emitted only after validation, duplicate checking, line-item persistence and invoice persistence all complete. If preparation or persistence fails, the uploaded object is deleted as compensation and that file receives a `FAILED` record. This is application-level compensation rather than a distributed transaction across PostgreSQL, S3 and OpenRouter.

### Prerequisites

- Java 21 or newer
- Maven 3.9+
- Node.js 20+
- A Neon PostgreSQL database
- An OpenRouter API key with credit/access to the selected vision model
- A private Neon Object Storage bucket named `invoices`

### Backend setup

1. Open `backend/.env` and replace every placeholder:

```properties
DATABASE_URL=jdbc:postgresql://YOUR_NEON_HOST/neondb?user=YOUR_NEON_USERNAME&password=YOUR_NEON_PASSWORD&sslmode=require
OPENROUTER_API_KEY=YOUR_OPENROUTER_API_KEY
FRONTEND_ORIGIN=http://localhost:5173
AWS_ENDPOINT_URL_S3=https://YOUR_NEON_STORAGE_ENDPOINT
AWS_ACCESS_KEY_ID=YOUR_NEON_STORAGE_ACCESS_KEY
AWS_SECRET_ACCESS_KEY=YOUR_NEON_STORAGE_SECRET_KEY
AWS_REGION=YOUR_NEON_STORAGE_REGION
OPENROUTER_MODEL=nvidia/nemotron-3.5-super-vl:free
```

The JDBC URL contains the database credentials; URL-encode special characters in the username and password. `OPENROUTER_MODEL` is optional and currently defaults to the verified `nvidia/nemotron-3.5-super-vl:free` route. Free-model availability can change, so production should pin a council-approved paid route and rerun the verification set before release.

The object-storage credentials must be scoped to the private `invoices` bucket. The application stores only the object key in PostgreSQL and creates ten-minute read links when a clerk opens an invoice.

2. Run the backend from the `backend` directory:

```bash
mvn spring-boot:run
```

Flyway creates the schema automatically. The API runs on `http://localhost:8080`; health is available at `/actuator/health`.

### Frontend setup

From `frontend`:

```bash
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies local API calls to the backend.

### Useful checks

```bash
cd backend
mvn test

cd ../frontend
npm run build
npm audit

# Requires an NVD API key for a practical first run
mvn org.owasp:dependency-check-maven:check -DnvdApiKey=$NVD_API_KEY
```

### API overview

- `POST /api/invoices/batches`: multipart batch upload under the `files` field.
- `GET /api/invoices/{id}`: retrieve one invoice.
- `GET /api/invoices/batches/{batchId}`: retrieve a batch.
- `PUT /api/invoices/{id}`: save clerk corrections and rerun validation/duplicate checks.
- `GET /api/invoices/{id}/document-access`: create a short-lived URL for the private original.

### Free challenge deployment

The production container builds React, embeds the static bundle in Spring Boot and runs both from one Render URL. This avoids placing secrets in frontend configuration and supports the application's long-running extraction request.

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/sarthakrawat498/InvoiceView)

Render reads `render.yaml` and asks for these secret values:

- `DATABASE_URL`
- `OPENROUTER_API_KEY`
- `AWS_ENDPOINT_URL_S3`
- `AWS_ACCESS_KEY_ID`
- `AWS_SECRET_ACCESS_KEY`
- `AWS_REGION`

The expected service URL is `https://invoiceview-sarthak-rawat.onrender.com`. If the service name changes, update both `name` and `FRONTEND_ORIGIN` in `render.yaml`. The free service sleeps after 15 idle minutes, so allow about a minute for the first cold start. Deployment limitations and the synthetic-data-only verdict are documented in [Security & Deployment](docs/SECURITY.md).

## How I checked it works

- The backend passes 22 offline tests covering normalization, validation, local discount derivation, document routing, schema generation, security headers, timeout configuration, per-file failure isolation and storage compensation.
- The frontend passes strict TypeScript compilation and creates a production Vite bundle.
- Flyway owns the database schema; Hibernate validates rather than mutates it.
- A live startup verified the Neon PostgreSQL connection, applied Flyway schema v4, and returned `UP` only after the private bucket health check passed.
- An opt-in live integration test verified the transaction-scoped PostgreSQL advisory lock used to serialize competing duplicate checks.
- A live correction-path check verified that printed line-discount rates are persisted, missing discount amounts/line totals are calculated locally, and the actual extraction model is returned to the review UI.
- Five synthetic invoices covering a digital PDF, low-quality scan, unusual landscape layout, two pages/16 rows, and mixed GST rates were checked field-by-field. The pinned model completed all five and matched all 32 printed line items. Detailed limitations and the failed unpinned-router run are recorded in the verification log.

Field-by-field sample results, timings, mismatches and provider failures are recorded in [Verification Log](docs/VERIFICATION_LOG.md).

## How I used AI tools

I used an AI coding assistant to research current Spring AI/OpenRouter capabilities, discuss architecture, scaffold implementation, identify validation and privacy risks, and run build checks. I reviewed the generated design and code, selected the final stack, and remain responsible for the submission. AI output is not treated as test evidence: invoice results are checked against manually established expected values.

The application itself uses an AI model through OpenRouter to extract candidate values. Deterministic application code—not the model—performs arithmetic, required-field, date, GSTIN, and duplicate checks.

## What I'd do next with more time

- Add authenticated reviewer identities and a complete correction audit trail.
- Implement the council-approved retention and deletion policy for private source documents.
- Benchmark several OpenRouter vision models against the final verification set.
- Add background jobs and per-file progress for larger batches.
- Add CSV/Excel export after review.
- Cross-check vendors and purchase orders against council master data.
- Add regional-language test coverage and accessibility testing with clerks.
- Calibrate document-quality indicators using a larger labelled dataset.

## Demo: deployment pending

The live URL and 3–5 minute walkthrough will be added after the Render Blueprint succeeds.

