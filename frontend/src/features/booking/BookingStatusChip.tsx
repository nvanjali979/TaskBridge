import Chip, { type ChipProps } from '@mui/material/Chip'
import type { BookingStatus } from '../../api/types'

/** Customer-facing labels: internal steps such as OFFERED are shown as "Finding a professional". */
const STATUS_LABEL: Record<BookingStatus, string> = {
  REQUESTED: 'Requested',
  MATCHING: 'Finding a professional',
  OFFERED: 'Finding a professional',
  CONFIRMED: 'Confirmed',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
  UNASSIGNED: 'No professional yet',
  CANCELLED: 'Cancelled',
  EXPIRED: 'Expired',
}

const STATUS_COLOR: Record<BookingStatus, ChipProps['color']> = {
  REQUESTED: 'info',
  MATCHING: 'info',
  OFFERED: 'info',
  CONFIRMED: 'success',
  IN_PROGRESS: 'primary',
  COMPLETED: 'success',
  UNASSIGNED: 'warning',
  CANCELLED: 'default',
  EXPIRED: 'default',
}

export function BookingStatusChip({ status, size = 'small' }: { status: BookingStatus; size?: ChipProps['size'] }) {
  return (
    <Chip
      label={STATUS_LABEL[status]}
      color={STATUS_COLOR[status]}
      size={size}
      variant={status === 'COMPLETED' ? 'outlined' : 'filled'}
    />
  )
}
