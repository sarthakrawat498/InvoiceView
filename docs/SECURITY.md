# Security & Deployment

## Deployment verdict

InvoiceView is suitable for a public challenge deployment **only with synthetic or anonymized invoices**. It is not ready for real council invoices on the public internet because the prototype intentionally has no user authentication or authorization.

The OpenRouter, database and object-storage secrets stay in the Spring Boot process. They are not referenced by React and are not included in the Vite bundle. However, an unauthenticated caller can still invoke the public upload endpoint and indirectly consume OpenRouter quota. CORS does not prevent scripts, curl or other servers from calling the API.

## Data and trust boundaries

- The browser sends invoice files and corrections to Spring Boot over HTTPS.
- The backend verifies file signatures and limits each file to 15 MB, each PDF to 12 pages and each batch to five files.
- Original documents are stored in the private `invoices` bucket under generated object keys.
- Digital PDF text or rendered scan-page images are sent to OpenRouter. This is external data processing and requires the council's provider/privacy approval for real invoices.
- Structured invoice data, raw model output and review state are stored in Neon PostgreSQL.
- Original-document access uses signed URLs that expire after ten minutes.
- A failed invoice triggers object-storage compensation and creates a retryable failure record without discarding successful siblings.

## Checks completed on 14 December 2026

| Check | Result |
|---|---|
| Repository secret scan | No real OpenRouter/AWS-style credentials found outside ignored environment files; only documented placeholders matched |
| Environment files | `backend/.env` and `frontend/.env` are ignored by Git |
| Frontend dependency audit | `npm audit` reported 0 known vulnerabilities across 71 dependencies |
| Backend tests | 22 offline tests passed; one opt-in Neon integration test is skipped by default |
| Backend vulnerability audit | OWASP Dependency-Check 13.1.0 was started but not completed because the initial 445,873-record NVD sync requires an NVD API key and warned it would take a very long time |
| Browser/API headers | API responses use `no-store`, `nosniff`, frame denial, no-referrer, restrictive permissions and API-only CSP headers |
| CORS | Restricted to one configured origin and only GET, POST, PUT and OPTIONS |
| Database/object storage | SSL database URL, private bucket, short-lived signed reads and no public object key in the frontend |

The incomplete backend vulnerability database sync is a deployment check still to close; it is not evidence that the backend is vulnerability-free. GitHub Dependabot configuration is included for Maven and npm.

## Secrets: what can and cannot leak

The API keys will not be embedded in the frontend if they are configured only as backend deployment secrets. Never create `VITE_OPENROUTER_API_KEY`, `VITE_DATABASE_URL` or any other `VITE_` secret: Vite deliberately exposes `VITE_` values to browser JavaScript.

Secrets could still leak through a committed `.env`, deployment logs, screenshots, an overly broad teammate role or a compromised hosting account. Before deployment:

1. Confirm `.env` has never been committed. If it has, rotate every contained credential; deleting the file from the latest commit is insufficient.
2. Put secrets in the backend host's encrypted environment/secret settings, never in source code or frontend settings.
3. Use separate development and deployment credentials.
4. Restrict the object-storage credentials to the private `invoices` bucket and only the operations required by this application.
5. Set an OpenRouter credit/spend limit and rotate the key after the challenge if the provider supports those controls.
6. Give the Neon database role only the privileges required for this schema; do not reuse an account-owner credential for a real pilot.

## Required settings for a synthetic public demo

- Use HTTPS for both frontend and backend.
- Set `FRONTEND_ORIGIN` to the exact deployed HTTPS frontend origin. Do not use `*`.
- Keep the Neon bucket private and verify public listing/read is disabled.
- Keep the database URL, OpenRouter key and storage credentials only on the backend host.
- Upload synthetic/anonymized invoices only and state that visibly in the UI.
- Configure OpenRouter budget limits and hosting-provider request/rate limits. Application concurrency is one, but there is no application-level per-user rate limiter.
- Verify the hosting provider allows requests longer than the 120-second AI timeout; otherwise uploads can be terminated by the platform before the application responds.
- Run the smoke test, health check, five-invoice verification set and document-access check against the deployed URLs.
- Run OWASP Dependency-Check with an NVD API key or enable an equivalent host/GitHub dependency scanner before announcing the deployment.

## Selected challenge deployment

The repository packages React and Spring Boot into one Docker image and deploys it as one Render web service. This keeps browser API calls same-origin, prevents frontend secret configuration, and avoids a serverless request-duration limit. Render currently documents up to 100 minutes for web-service HTTP responses; InvoiceView limits its OpenRouter request to 120 seconds.

The free service has 512 MB RAM, 0.1 CPU, may restart, and sleeps after 15 idle minutes. A cold request can therefore take roughly a minute before invoice processing begins. The image limits the JVM to 70% of container memory, uses Serial GC and one active processor. Render's liveness check avoids querying Neon or object storage on every platform health probe.

The deployment Blueprint intentionally contains no secrets. Render prompts for `DATABASE_URL`, `OPENROUTER_API_KEY`, `AWS_ENDPOINT_URL_S3`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` and `AWS_REGION` during setup.
