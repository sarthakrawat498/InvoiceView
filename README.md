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
```

### API overview

- `POST /api/invoices/batches`: multipart batch upload under the `files` field.
- `GET /api/invoices/{id}`: retrieve one invoice.
- `GET /api/invoices/batches/{batchId}`: retrieve a batch.
- `PUT /api/invoices/{id}`: save clerk corrections and rerun validation/duplicate checks.
- `GET /api/invoices/{id}/document-access`: create a short-lived URL for the private original.

## How I checked it works

- The backend passes 20 offline tests covering normalization, validation, local discount derivation, document routing, schema generation, timeout configuration, per-file failure isolation and storage compensation.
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

