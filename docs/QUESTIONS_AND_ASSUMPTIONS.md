# Questions & Assumptions

## Confirmed answers

| Question | Answer |
|---|---|
| Target jurisdiction | India |
| Backend/frontend | Spring Boot and React |
| AI gateway | OpenRouter, integrated using Spring AI |
| Database | Neon PostgreSQL |
| Authentication | Not required for the prototype |
| Batch upload | Required |
| Clerk corrections | Required |
| Duplicate identity | Normalized vendor ID/GSTIN (vendor name fallback) + invoice number |
| Duplicate fallback | Vendor + total amount + invoice date when invoice number is unavailable |
| Sample invoices | Will be supplied separately and may use varied layouts |
| Source storage | Private Neon Object Storage bucket named `invoices` |

## Working assumptions where answers are missing

- The tool supports review and never authorises payment.
- Only anonymized or synthetic documents are accepted on a public deployment.
- The initial supported types are PDF, PNG, JPG/JPEG, and WebP.
- Password-protected PDFs and unsupported document types fail with a clear per-file message.
- One failed file does not fail the rest of a batch. All preparation, validation, duplicate checking and persistence for one invoice must complete before that invoice is reported successful.
- Source-object upload and PostgreSQL cannot share a distributed transaction; failed work is compensated by deleting the uploaded object.
- Free-tier model calls run one at a time by default; concurrency is configurable after provider rate limits are known.
- Original documents are stored privately for source comparison; the retention period is still unconfirmed.
- Source access uses short-lived signed URLs and the bucket remains private.
- No reviewer identity is claimed without authentication.
- Records are shared within the prototype database, so the live demo must not receive confidential invoices.
- Currency is stored per invoice; INR is inferred from the rupee symbol when necessary.
- Model-produced confidence percentages are not presented as calibrated probabilities.
- Ready-for-review means configured checks passed, not that payment is approved.
- Corrected values become the canonical values used by later duplicate checks.
