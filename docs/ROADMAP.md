# Delivery Roadmap

Status: **7 of 8 phases complete. Phase 8 is in progress.**

| Phase | Outcome | Status |
|---:|---|---|
| 1 | Confirm scope, council questions, assumptions, stack, and risk model | Complete |
| 2 | Create Spring Boot/React foundations and environment-driven configuration | Complete |
| 3 | Model invoices in Neon PostgreSQL with Flyway migrations | Complete |
| 4 | Build multi-file ingestion, private source storage, text-first PDF handling, and Spring AI/OpenRouter extraction | Complete; sample accuracy not yet measured |
| 5 | Add arithmetic, required-field, date, GSTIN, and duplicate checks | Complete |
| 6 | Build the clerk review UI, source preview, corrections, and rechecking | Complete |
| 7 | Run 5+ invoices, record every mismatch, harden edge cases, and add regression tests | Complete; five synthetic invoices and 32 line items verified |
| 8 | Deploy frontend/backend, configure production secrets/CORS, record demo, and finalize submission links | In progress; Render container and Blueprint prepared |

Phase 7 uses observed results rather than treating a green build as extraction evidence. The unpinned free router failed four of five files, while the pinned compatible route completed all five; both outcomes are retained in the verification log.

Performance hardening completed before sample benchmarking: deterministic values are calculated locally, digital PDF text is extracted locally, only scan-like pages are sent as images, requests have finite retries/timeouts, and free-tier preparation concurrency defaults to one file. Each invoice is isolated so one failed file can be retried without losing successful siblings.
