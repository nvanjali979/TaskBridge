import Alert from '@mui/material/Alert'
import Step from '@mui/material/Step'
import StepLabel from '@mui/material/StepLabel'
import Stepper from '@mui/material/Stepper'
import Typography from '@mui/material/Typography'
import type { Booking, BookingStatus } from '../../api/types'
import { formatDateTime } from '../../lib/format'

const STEPS = ['Requested', 'Finding a professional', 'Confirmed', 'On the day', 'Completed']

/** How many steps are complete for each status; the next step is shown as active. */
const DONE_STEPS: Partial<Record<BookingStatus, number>> = {
  REQUESTED: 1,
  MATCHING: 1,
  OFFERED: 1,
  UNASSIGNED: 1,
  CONFIRMED: 3,
  IN_PROGRESS: 3,
  COMPLETED: 5,
}

export function BookingTimeline({ booking }: { booking: Booking }) {
  if (booking.status === 'CANCELLED' || booking.status === 'EXPIRED') {
    const change = [...booking.history].reverse().find((h) => h.to === booking.status)
    return (
      <Alert severity="info">
        {booking.status === 'CANCELLED' ? 'This booking was cancelled' : 'This booking expired'}
        {change ? ` on ${formatDateTime(change.at)}` : ''}.
        {change?.reason ? ` Reason: ${change.reason}` : ''}
      </Alert>
    )
  }

  const done = DONE_STEPS[booking.status] ?? 0
  const caption: Partial<Record<number, string>> = {
    0: formatDateTime(booking.createdAt),
    ...(booking.status === 'UNASSIGNED' ? { 1: 'No professional is available for this time yet' } : {}),
    ...(booking.status === 'OFFERED' ? { 1: 'Waiting for a professional to confirm' } : {}),
    ...(booking.status === 'IN_PROGRESS' ? { 3: 'Work in progress' } : {}),
  }

  return (
    <Stepper activeStep={done} alternativeLabel>
      {STEPS.map((label, index) => (
        <Step key={label} completed={index < done}>
          <StepLabel
            error={booking.status === 'UNASSIGNED' && index === 1}
            optional={caption[index] ? <Typography variant="caption">{caption[index]}</Typography> : undefined}
          >
            {label}
          </StepLabel>
        </Step>
      ))}
    </Stepper>
  )
}
