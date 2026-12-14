# Verification Log

Run date: 14 December 2026 (IST)

Verification model: `nvidia/nemotron-3.5-super-vl:free`, explicitly pinned through OpenRouter. The PDFs are synthetic and were visually checked from rendered pages before comparison.

## Verification method

For each invoice:

1. Manually transcribe the expected vendor, GSTIN, invoice number, dates, line items, tax components, subtotal, and grand total.
2. Run the document through InvoiceView without changing the prompt or expected values.
3. Compare every extracted field with the manual ground truth.
4. Independently recalculate line totals, subtotal, taxes, and final total.
5. Record extraction mistakes, validation warnings, clerk corrections, and duplicate behaviour.
6. Re-run where necessary and record the model name; do not silently replace a failed result.

## Test matrix

| # | Test document | Messiness/edge case | Expected result | Actual extraction | What was wrong | How checked | Status |
|---:|---|---|---|---|---|---|---|
| 1 | `output/pdf/01_clean_digital_invoice.pdf` | Clean digital PDF | Aravalli; IV-2026-001; 02/12/2026; 3 rows; ₹44,000 + ₹7,920 = ₹51,920 | All expected header fields, dates, PO, totals and 3 rows matched | No extraction mismatch. The model supplied combined tax although only CGST/SGST components were printed. | Rendered source comparison and independent arithmetic | Pass; 32.59 s |
| 2 | `output/pdf/02_low_quality_scanned_invoice.pdf` | Low-quality scan/photo | Blue Lotus; BLC/26-27/118; 05/12/2026; 4 rows; ₹39,000 + ₹1,950 = ₹40,950 | All expected header fields, totals and 4 rows matched | Missing discount represented as null, not zero. Combined tax was derived from two printed components. | Rendered source comparison and independent arithmetic | Pass; 18.71 s |
| 3 | `output/pdf/03_skewed_unusual_layout_invoice.pdf` | Landscape, skewed and asymmetric layout | Northstar; NS-INV-7784; 07/12/2026; 4 rows; ₹33,400 + ₹6,012 = ₹39,412 | All expected header fields, totals and 4 rows matched | No extraction mismatch. Combined tax was derived from CGST/SGST components. | Rendered source comparison and independent arithmetic | Pass; 87.46 s |
| 4 | `output/pdf/04_multi_page_line_items_invoice.pdf` | Two pages and 16 line items | Meridian; MFE/2026-27/0421; 08/12/2026; 16 rows; ₹1,20,420 + ₹21,675.60 = ₹1,42,095.60 | All expected header fields, totals and all 16 rows from both pages matched | Missing discount represented as null, not zero. Combined tax was derived from CGST/SGST components. | Both rendered pages, row-by-row comparison and arithmetic | Pass; 33.69 s |
| 5 | `output/pdf/05_mixed_gst_interstate_invoice.pdf` | Line discounts and mixed 5%/12%/18% IGST | Saffron; STS/DEL/26-27/901; 10/12/2026; 5 rows; gross ₹90,100 − ₹4,100 + ₹13,590 = ₹99,590 | Header fields, five taxable line totals, per-line tax, taxable subtotal, tax total and grand total matched | Initial schema did not retain row discount evidence. Post-run hardening now stores printed 10%/4% rates and locally derives ₹3,600/₹500 amounts with provenance messages. | Rendered source, per-rate GST table, independent arithmetic and live v4 persistence check | Pass after hardening; 24.14 s extraction |
| 6 | Repeated uploads of all five documents | Same vendor and invoice number | Duplicate warning against stored history | Every successful retry returned `POSSIBLE_DUPLICATE` with `SAME_VENDOR_AND_INVOICE_NUMBER` | Synthetic GSTINs also produced checksum warnings as expected; these are fixture properties, not OCR errors. | Compared normalized vendor/GSTIN and invoice-number keys with returned match IDs | Pass |

## Reliability and performance observation

An initial five-file batch using the unpinned `openrouter/free` route took 271.24 seconds. Four invoices failed independently: model calls reached the 90-second timeout, and one call also logged an empty structured JSON response. The two-page invoice succeeded, proving successful siblings were preserved. Each failed upload was compensated by deleting its source object and recording a retryable `FAILED` invoice.

After pinning `nvidia/nemotron-3.5-super-vl:free`, all five invoices succeeded individually. Observed latency was 18.71-87.46 seconds, mean 39.32 seconds and median 32.59 seconds. This demonstrates that explicit model selection matters more than further local processing optimization for the current workload.

## Observed extraction limitations

- Missing numeric values are now requested as `-1` and normalized to null; zero is reserved for a zero explicitly printed by the document.
- Flyway v4 stores row discount rate and amount. When the model captures the printed rate but omits amount/line total, application code derives them from printed quantity and unit price and adds INFO provenance issues. A live check returned ₹3,600/₹32,400 and ₹500/₹12,000 for the two discounted rows.
- The model derived a combined tax total when documents printed separate CGST/SGST components. The derived values were correct and independently validated, but this is not direct transcription.
- All five fixture vendor GSTINs intentionally fail checksum validation. The application correctly kept the extracted values and raised human-review warnings.
- Free OpenRouter capacity is variable. The pinned route was materially more reliable than `openrouter/free`, but a production pilot should benchmark and pin a paid/provider-approved model.

## Application-level checks already exercised

| Check | Evidence |
|---|---|
| Vendor-name normalization | Unit test covers punctuation and `Pvt. Ltd.` suffix normalization |
| Invoice-number normalization | Unit test covers separators and case |
| GSTIN normalization | Unit test covers whitespace and case |
| GSTIN validation | Unit test covers the base-36 checksum used for the final GSTIN character |
| Reconciled totals | Unit test confirms a valid subtotal/tax/grand-total combination has no issue |
| Incorrect line and grand totals | Unit test confirms mismatch warnings are created |
| Per-invoice failure isolation | Unit test confirms one failed file does not discard a successful sibling |
| Object compensation | Unit test confirms an uploaded object is deleted when extraction fails |
| Digital/scanned PDF routing | Tests confirm digital text stays local and scan-like pages use vision media |
| Frontend production build | TypeScript and Vite build complete successfully |
| Backend build | 20 offline tests pass on Java 25 with the application compiled for Java 21; one live-only test is skipped by default |
| Neon PostgreSQL | Live integration checks connected successfully; Flyway validated four migrations and confirmed schema v4 |
| Concurrent duplicate protection | Live integration test acquired the transaction-scoped PostgreSQL advisory lock used by duplicate checking |
| Private object storage | Application health returned `UP` with the Neon bucket health contributor enabled |
| Discount persistence/provenance | Live API update returned printed 10%/4% rates, locally derived ₹3,600/₹500 amounts and actual model name |

## Known verification gaps

- Five synthetic documents are useful regression evidence but are not a statistically meaningful accuracy benchmark.
- Regional-language, handwritten, password-protected, credit-note and genuinely damaged invoices remain untested.
- Model behaviour may differ by OpenRouter model/provider route; every future verification run must record the actual route.
- Real privacy/compliance suitability is outside a public prototype and requires council/provider review.
