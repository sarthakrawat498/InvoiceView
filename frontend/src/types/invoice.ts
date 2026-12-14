export type ProcessingStatus =
  | 'PROCESSING'
  | 'READY_FOR_REVIEW'
  | 'NEEDS_ATTENTION'
  | 'POSSIBLE_DUPLICATE'
  | 'FAILED'

export interface ValidationIssue {
  severity: 'INFO' | 'WARNING' | 'ERROR'
  field: string | null
  code: string
  message: string
}

export interface LineItem {
  position: number
  description: string | null
  quantity: number | null
  unitPrice: number | null
  discountRate: number | null
  discountAmount: number | null
  taxRate: number | null
  taxAmount: number | null
  lineTotal: number | null
  hsnSac: string | null
}

export interface Invoice {
  id: string
  batchId: string
  filename: string
  status: ProcessingStatus
  vendorName: string | null
  vendorGstin: string | null
  invoiceNumber: string | null
  invoiceDate: string | null
  dueDate: string | null
  purchaseOrderNumber: string | null
  currency: string | null
  subtotal: number | null
  discountTotal: number | null
  taxTotal: number | null
  grandTotal: number | null
  modelName: string | null
  documentAvailable: boolean
  originalFileSize: number | null
  failureReason: string | null
  createdAt: string
  lineItems: LineItem[]
  issues: ValidationIssue[]
}

export interface BatchUploadResponse {
  batchId: string
  invoices: Invoice[]
}

export interface DocumentAccess {
  url: string
  expiresAt: string
}
