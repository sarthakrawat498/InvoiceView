import { AlertTriangle, CheckCircle2, CircleX, Copy } from 'lucide-react'
import type { ProcessingStatus } from '../types/invoice'

const labels: Record<ProcessingStatus, string> = {
  PROCESSING: 'Processing',
  READY_FOR_REVIEW: 'Ready for review',
  NEEDS_ATTENTION: 'Needs attention',
  POSSIBLE_DUPLICATE: 'Possible duplicate',
  FAILED: 'Failed',
}

export function StatusBadge({ status }: { status: ProcessingStatus }) {
  const Icon = status === 'READY_FOR_REVIEW'
    ? CheckCircle2
    : status === 'POSSIBLE_DUPLICATE'
      ? Copy
      : status === 'FAILED'
        ? CircleX
        : AlertTriangle

  return (
    <span className={`status status--${status.toLowerCase()}`}>
      <Icon size={15} aria-hidden="true" />
      {labels[status]}
    </span>
  )
}
