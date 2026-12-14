import { useEffect, useState } from 'react'
import { AlertCircle, CheckCircle2, ExternalLink, FileWarning, LoaderCircle, Plus, RefreshCw, Save, Trash2 } from 'lucide-react'
import { getDocumentAccess, updateInvoice } from '../api/invoices'
import type { Invoice } from '../types/invoice'
import { StatusBadge } from './StatusBadge'

function money(value: number | null, currency: string | null) {
  if (value == null) return 'Not found'
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: currency ?? 'INR',
  }).format(value)
}

function Field({ label, value, type = 'text', onChange }: {
  label: string
  value: string | null
  type?: string
  onChange: (value: string) => void
}) {
  return (
    <label className="field">
      <span>{label}</span>
      <input type={type} value={value ?? ''} placeholder="Not found" onChange={(event) => onChange(event.target.value)} />
    </label>
  )
}

function numberOrNull(value: string): number | null {
  return value === '' ? null : Number(value)
}

export function InvoiceDetails({ invoice, onSaved }: { invoice: Invoice; onSaved: (invoice: Invoice) => void }) {
  const [draft, setDraft] = useState(invoice)
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)
  const [documentUrl, setDocumentUrl] = useState<string | null>(null)
  const [documentLoading, setDocumentLoading] = useState(false)
  const [documentError, setDocumentError] = useState<string | null>(null)

  useEffect(() => {
    setDraft(invoice)
    setSaveError(null)
  }, [invoice])

  useEffect(() => {
    let cancelled = false
    setDocumentUrl(null)
    setDocumentError(null)
    if (!invoice.documentAvailable) return () => { cancelled = true }

    setDocumentLoading(true)
    getDocumentAccess(invoice.id)
      .then((access) => {
        if (!cancelled) setDocumentUrl(access.url)
      })
      .catch((cause) => {
        if (!cancelled) setDocumentError(cause instanceof Error ? cause.message : 'Could not load the original document')
      })
      .finally(() => {
        if (!cancelled) setDocumentLoading(false)
      })
    return () => { cancelled = true }
  }, [invoice.id, invoice.documentAvailable])

  async function refreshDocument() {
    setDocumentLoading(true)
    setDocumentError(null)
    try {
      const access = await getDocumentAccess(invoice.id)
      setDocumentUrl(access.url)
    } catch (cause) {
      setDocumentError(cause instanceof Error ? cause.message : 'Could not load the original document')
    } finally {
      setDocumentLoading(false)
    }
  }

  function setText(key: keyof Invoice, value: string) {
    setDraft((current) => ({ ...current, [key]: value || null }))
  }

  function setAmount(key: 'subtotal' | 'discountTotal' | 'taxTotal' | 'grandTotal', value: string) {
    setDraft((current) => ({ ...current, [key]: numberOrNull(value) }))
  }

  function setLineItem(position: number, key: string, value: string, numeric = false) {
    setDraft((current) => ({
      ...current,
      lineItems: current.lineItems.map((item) => item.position === position
        ? { ...item, [key]: numeric ? numberOrNull(value) : value || null }
        : item),
    }))
  }

  function addLineItem() {
    setDraft((current) => ({
      ...current,
      lineItems: [...current.lineItems, {
        position: current.lineItems.length + 1,
        description: null,
        quantity: null,
        unitPrice: null,
        discountRate: null,
        discountAmount: null,
        taxRate: null,
        taxAmount: null,
        lineTotal: null,
        hsnSac: null,
      }],
    }))
  }

  function removeLineItem(position: number) {
    setDraft((current) => ({
      ...current,
      lineItems: current.lineItems
        .filter((item) => item.position !== position)
        .map((item, index) => ({ ...item, position: index + 1 })),
    }))
  }

  async function saveChanges() {
    setSaving(true)
    setSaveError(null)
    try {
      const saved = await updateInvoice(draft)
      setDraft(saved)
      onSaved(saved)
    } catch (cause) {
      setSaveError(cause instanceof Error ? cause.message : 'Could not save changes')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="details">
      <header className="details__header">
        <div>
          <p className="eyebrow">Extracted invoice</p>
          <h2>{invoice.filename}</h2>
        </div>
        <StatusBadge status={draft.status} />
      </header>

      <section className="review-card source-card">
        <div className="section-heading source-heading">
          <div>
            <h3>Original invoice</h3>
            <p>Stored privately. This view uses a short-lived access link.</p>
          </div>
          <div className="source-actions">
            <button className="icon-button" type="button" onClick={refreshDocument} disabled={documentLoading || !invoice.documentAvailable} aria-label="Refresh document access">
              <RefreshCw className={documentLoading ? 'spin' : ''} size={16} /> Refresh
            </button>
            {documentUrl && <a className="icon-button" href={documentUrl} target="_blank" rel="noreferrer"><ExternalLink size={16} /> Open</a>}
          </div>
        </div>
        {documentLoading && <div className="source-state"><LoaderCircle className="spin" size={22} /> Loading original…</div>}
        {!documentLoading && documentError && <div className="source-state source-state--error"><FileWarning size={22} /> {documentError}</div>}
        {!documentLoading && !documentError && !invoice.documentAvailable && <div className="source-state"><FileWarning size={22} /> Original document unavailable.</div>}
        {!documentLoading && documentUrl && (/\.(png|jpe?g|webp)(?:$|\?)/i.test(invoice.filename)
          ? <img className="source-preview source-preview--image" src={documentUrl} alt={`Original invoice ${invoice.filename}`} />
          : <object className="source-preview" data={documentUrl} type="application/pdf">
              <p>Preview is not supported by this browser. <a href={documentUrl} target="_blank" rel="noreferrer">Open the original invoice</a>.</p>
            </object>)}
      </section>

      {invoice.status === 'FAILED' && (
        <section className="review-card extraction-error">
          <AlertCircle size={24} />
          <div><h3>Extraction failed</h3><p>{invoice.failureReason ?? 'The invoice could not be processed.'}</p></div>
        </section>
      )}

      <section className="review-card">
        <div className="section-heading">
          <div>
            <h3>Invoice details</h3>
            <p>Review these values against the source document before approval.</p>
          </div>
        </div>
        <div className="field-grid">
          <Field label="Vendor" value={draft.vendorName} onChange={(value) => setText('vendorName', value)} />
          <Field label="Vendor GSTIN" value={draft.vendorGstin} onChange={(value) => setText('vendorGstin', value)} />
          <Field label="Invoice number" value={draft.invoiceNumber} onChange={(value) => setText('invoiceNumber', value)} />
          <Field label="Invoice date" value={draft.invoiceDate} type="date" onChange={(value) => setText('invoiceDate', value)} />
          <Field label="Due date" value={draft.dueDate} type="date" onChange={(value) => setText('dueDate', value)} />
          <Field label="Purchase order" value={draft.purchaseOrderNumber} onChange={(value) => setText('purchaseOrderNumber', value)} />
          <Field label="Currency" value={draft.currency} onChange={(value) => setText('currency', value.toUpperCase())} />
        </div>
      </section>

      <section className="review-card">
        <div className="section-heading">
          <div>
            <h3>Line items</h3>
            <p>{draft.lineItems.length} item{draft.lineItems.length === 1 ? '' : 's'} extracted</p>
          </div>
          <button className="icon-button" type="button" onClick={addLineItem}><Plus size={16} /> Add line</button>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th><th>Description</th><th>HSN/SAC</th><th>Qty</th><th>Rate</th><th>Disc. %</th><th>Disc. amount</th><th>Tax %</th><th>Tax amount</th><th>Total</th><th></th>
              </tr>
            </thead>
            <tbody>
              {draft.lineItems.map((item) => (
                <tr key={item.position}>
                  <td>{item.position}</td>
                  <td><input className="table-input table-input--description" value={item.description ?? ''} onChange={(event) => setLineItem(item.position, 'description', event.target.value)} /></td>
                  <td><input className="table-input" value={item.hsnSac ?? ''} onChange={(event) => setLineItem(item.position, 'hsnSac', event.target.value)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.quantity ?? ''} onChange={(event) => setLineItem(item.position, 'quantity', event.target.value, true)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.unitPrice ?? ''} onChange={(event) => setLineItem(item.position, 'unitPrice', event.target.value, true)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.discountRate ?? ''} onChange={(event) => setLineItem(item.position, 'discountRate', event.target.value, true)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.discountAmount ?? ''} onChange={(event) => setLineItem(item.position, 'discountAmount', event.target.value, true)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.taxRate ?? ''} onChange={(event) => setLineItem(item.position, 'taxRate', event.target.value, true)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.taxAmount ?? ''} onChange={(event) => setLineItem(item.position, 'taxAmount', event.target.value, true)} /></td>
                  <td><input className="table-input table-input--number" type="number" step="any" value={item.lineTotal ?? ''} onChange={(event) => setLineItem(item.position, 'lineTotal', event.target.value, true)} /></td>
                  <td><button className="row-delete" type="button" onClick={() => removeLineItem(item.position)} aria-label={`Remove line ${item.position}`}><Trash2 size={15} /></button></td>
                </tr>
              ))}
              {draft.lineItems.length === 0 && (
                <tr><td colSpan={11} className="table-empty">No line items were detected. Add a line to correct the extraction.</td></tr>
              )}
            </tbody>
          </table>
        </div>
        <dl className="totals totals--editable">
          <div><dt>Subtotal</dt><dd><input type="number" step="0.01" value={draft.subtotal ?? ''} onChange={(e) => setAmount('subtotal', e.target.value)} /></dd></div>
          <div><dt>Discount</dt><dd><input type="number" step="0.01" value={draft.discountTotal ?? ''} onChange={(e) => setAmount('discountTotal', e.target.value)} /></dd></div>
          <div><dt>Tax</dt><dd><input type="number" step="0.01" value={draft.taxTotal ?? ''} onChange={(e) => setAmount('taxTotal', e.target.value)} /></dd></div>
          <div className="totals__grand"><dt>Grand total</dt><dd><input type="number" step="0.01" value={draft.grandTotal ?? ''} onChange={(e) => setAmount('grandTotal', e.target.value)} /></dd></div>
        </dl>
      </section>

      <section className="review-card">
        <div className="section-heading">
          <div>
            <h3>Verification checks</h3>
            <p>Evidence from deterministic checks, not an AI confidence percentage.</p>
            {draft.modelName && <p>Extraction model: {draft.modelName}</p>}
          </div>
        </div>
        {draft.issues.length === 0 ? (
          <div className="check-ok"><CheckCircle2 size={19} /> All configured checks passed.</div>
        ) : (
          <ul className="issues">
            {draft.issues.map((issue, index) => (
              <li key={`${issue.code}-${index}`} className={`issue issue--${issue.severity.toLowerCase()}`}>
                <AlertCircle size={18} />
                <div><strong>{issue.message}</strong><span>{issue.field ? `Field: ${issue.field}` : issue.code}</span></div>
              </li>
            ))}
          </ul>
        )}
      </section>
      <div className="save-bar">
        <div>{saveError && <span className="save-error">{saveError}</span>}</div>
        <button className="button button--primary save-button" type="button" disabled={saving} onClick={saveChanges}>
          {saving ? <><LoaderCircle className="spin" size={17} /> Saving…</> : <><Save size={17} /> Save corrections &amp; recheck</>}
        </button>
      </div>
    </div>
  )
}
