import { useRef, useState } from 'react'
import { FileText, LoaderCircle, ShieldCheck, UploadCloud, X } from 'lucide-react'
import { uploadInvoices } from './api/invoices'
import { InvoiceDetails } from './components/InvoiceDetails'
import { StatusBadge } from './components/StatusBadge'
import type { Invoice } from './types/invoice'

const ACCEPTED = '.pdf,.png,.jpg,.jpeg,.webp'

export default function App() {
  const inputRef = useRef<HTMLInputElement>(null)
  const [files, setFiles] = useState<File[]>([])
  const [invoices, setInvoices] = useState<Invoice[]>([])
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const selected = invoices.find((invoice) => invoice.id === selectedId) ?? invoices[0]

  function addFiles(next: File[]) {
    const supported = next.filter((file) => /\.(pdf|png|jpe?g|webp)$/i.test(file.name))
    const available = Math.max(5 - files.length, 0)
    if (supported.length !== next.length) setError('Only PDF, PNG, JPG and WebP files are supported.')
    else if (supported.length > available) setError('A batch can contain at most 5 files.')
    else setError(null)
    setFiles((current) => [...current, ...supported.slice(0, available)])
  }

  async function submit() {
    if (!files.length) return
    setBusy(true)
    setError(null)
    try {
      const batch = await uploadInvoices(files)
      setInvoices(batch.invoices)
      setSelectedId(batch.invoices[0]?.id ?? null)
      setFiles([])
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Upload failed')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="/" aria-label="InvoiceView home">
          <span className="brand__mark"><FileText size={20} /></span>
          <span>Invoice<span>View</span></span>
        </a>
        <div className="privacy-note"><ShieldCheck size={16} /> Use anonymised invoices only</div>
      </header>

      <main>
        <section className="hero">
          <p className="eyebrow">Accounts payable review</p>
          <h1>Turn invoices into<br /><em>verified data.</em></h1>
          <p>Upload supplier invoices in a batch. InvoiceView extracts the details, checks the maths, and shows exactly what needs a human look.</p>
        </section>

        <section className="workspace">
          <aside className="upload-column">
            <div
              className="dropzone"
              onDragOver={(event) => event.preventDefault()}
              onDrop={(event) => {
                event.preventDefault()
                addFiles(Array.from(event.dataTransfer.files))
              }}
            >
              <span className="dropzone__icon"><UploadCloud size={25} /></span>
              <h2>Drop invoices here</h2>
              <p>PDF, PNG, JPG or WebP · up to 5 files</p>
              <button type="button" className="button button--secondary" onClick={() => inputRef.current?.click()}>
                Choose files
              </button>
              <input
                ref={inputRef}
                hidden
                type="file"
                multiple
                accept={ACCEPTED}
                onChange={(event) => {
                  addFiles(Array.from(event.target.files ?? []))
                  event.currentTarget.value = ''
                }}
              />
            </div>

            {files.length > 0 && (
              <div className="queue">
                <div className="queue__heading"><strong>Ready to process</strong><span>{files.length}/5</span></div>
                {files.map((file, index) => (
                  <div className="queued-file" key={`${file.name}-${file.lastModified}`}>
                    <FileText size={18} />
                    <div><strong>{file.name}</strong><span>{(file.size / 1024 / 1024).toFixed(2)} MB</span></div>
                    <button aria-label={`Remove ${file.name}`} onClick={() => setFiles((items) => items.filter((_, i) => i !== index))}><X size={16} /></button>
                  </div>
                ))}
                <button className="button button--primary" type="button" disabled={busy} onClick={submit}>
                  {busy ? <><LoaderCircle className="spin" size={18} /> Extracting invoices…</> : `Process ${files.length} invoice${files.length === 1 ? '' : 's'}`}
                </button>
              </div>
            )}
            {error && <p className="inline-error">{error}</p>}

            {invoices.length > 0 && (
              <div className="batch-list">
                <p className="eyebrow">Current batch</p>
                {invoices.map((invoice) => (
                  <button
                    type="button"
                    className={invoice.id === selected?.id ? 'batch-item batch-item--active' : 'batch-item'}
                    key={invoice.id}
                    onClick={() => setSelectedId(invoice.id)}
                  >
                    <div><strong>{invoice.filename}</strong><span>{invoice.vendorName ?? 'Vendor not found'}</span></div>
                    <StatusBadge status={invoice.status} />
                  </button>
                ))}
              </div>
            )}
          </aside>

          <section className="result-column">
            {selected ? <InvoiceDetails invoice={selected} onSaved={(saved) => setInvoices((current) => current.map((item) => item.id === saved.id ? saved : item))} /> : (
              <div className="empty-panel">
                <span><FileText size={34} /></span>
                <h2>Your extracted invoices will appear here</h2>
                <p>Start by adding one or more invoices. Each file is processed independently.</p>
              </div>
            )}
          </section>
        </section>
      </main>

      <footer>InvoiceView assists review—it does not authorise payment.</footer>
    </div>
  )
}
