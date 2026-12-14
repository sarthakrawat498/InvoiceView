import type { BatchUploadResponse, DocumentAccess, Invoice } from '../types/invoice'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

export async function uploadInvoices(files: File[]): Promise<BatchUploadResponse> {
  const form = new FormData()
  files.forEach((file) => form.append('files', file))

  const response = await fetch(`${API_BASE_URL}/api/invoices/batches`, {
    method: 'POST',
    body: form,
  })

  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new Error(problem?.detail ?? `Upload failed with status ${response.status}`)
  }
  return response.json()
}

export async function updateInvoice(invoice: Invoice): Promise<Invoice> {
  const response = await fetch(`${API_BASE_URL}/api/invoices/${invoice.id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      vendorName: invoice.vendorName,
      vendorGstin: invoice.vendorGstin,
      invoiceNumber: invoice.invoiceNumber,
      invoiceDate: invoice.invoiceDate,
      dueDate: invoice.dueDate,
      purchaseOrderNumber: invoice.purchaseOrderNumber,
      currency: invoice.currency,
      subtotal: invoice.subtotal,
      discountTotal: invoice.discountTotal,
      taxTotal: invoice.taxTotal,
      grandTotal: invoice.grandTotal,
      lineItems: invoice.lineItems,
    }),
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new Error(problem?.detail ?? `Save failed with status ${response.status}`)
  }
  return response.json()
}

export async function getDocumentAccess(invoiceId: string): Promise<DocumentAccess> {
  const response = await fetch(`${API_BASE_URL}/api/invoices/${invoiceId}/document-access`)
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new Error(problem?.detail ?? `Document access failed with status ${response.status}`)
  }
  return response.json()
}
