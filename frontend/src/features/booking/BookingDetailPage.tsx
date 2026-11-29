import ArrowBackRounded from '@mui/icons-material/ArrowBackRounded'
import PhoneOutlined from '@mui/icons-material/PhoneOutlined'
import Alert from '@mui/material/Alert'
import AlertTitle from '@mui/material/AlertTitle'
import Avatar from '@mui/material/Avatar'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Chip from '@mui/material/Chip'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState, type ReactNode } from 'react'
import { Link as RouterLink, useLocation, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { FEATURES } from '../../config/features'
import type { Booking } from '../../api/types'
import { PageLoader } from '../../components/PageLoader'
import { formatAddress, formatDate, formatDuration, formatEuro, formatPriceRange, formatTime } from '../../lib/format'
import { BookingStatusChip } from './BookingStatusChip'
import { BookingTimeline } from './BookingTimeline'
import { useBooking, useCancelBooking } from './hooks'

export function BookingDetailPage() {
  const { id = '' } = useParams()
  const location = useLocation()
  const justCreated = (location.state as { justCreated?: boolean } | null)?.justCreated === true
  const booking = useBooking(id)

  if (booking.isPending) return <PageLoader />
  if (booking.isError) {
    return (
      <Alert severity="error" action={<Button component={RouterLink} to="/customer">My bookings</Button>}>
        {booking.error instanceof ApiError && booking.error.status === 404
          ? 'This booking does not exist.'
          : `The booking could not be loaded: ${booking.error.message}`}
      </Alert>
    )
  }
  return <BookingDetail booking={booking.data} justCreated={justCreated} />
}

function BookingDetail({ booking, justCreated }: { booking: Booking; justCreated: boolean }) {
  const [cancelOpen, setCancelOpen] = useState(false)
  const { arrivalWindow: w, price } = booking

  return (
    <Stack spacing={3}>
      <Link component={RouterLink} to="/customer" underline="hover" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
        <ArrowBackRounded fontSize="small" /> My bookings
      </Link>

      {justCreated && booking.status === 'REQUESTED' && (
        <Alert severity="success">
          <AlertTitle>Request received</AlertTitle>
          Your reference is <strong>{booking.reference}</strong>.{' '}
          {FEATURES.jobOffers
            ? 'Next, we match you with a suitable professional nearby, and you can follow the progress on this page.'
            : 'You can follow its status on this page.'}
        </Alert>
      )}

      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 2, alignItems: 'center', justifyContent: 'space-between' }}>
        <Box>
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
            <Typography variant="h4" component="h1">
              {booking.service.name}
            </Typography>
            <BookingStatusChip status={booking.status} size="medium" />
          </Stack>
          <Typography color="text.secondary">Reference {booking.reference}</Typography>
        </Box>
        {booking.cancellable && (
          <Button color="error" variant="outlined" onClick={() => setCancelOpen(true)}>
            Cancel booking
          </Button>
        )}
      </Box>

      <Card>
        <CardContent sx={{ py: 4 }}>
          <BookingTimeline booking={booking} />
        </CardContent>
      </Card>

      {booking.professional && (
        <Card sx={{ borderColor: 'success.main' }}>
          <CardContent sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 2 }}>
            <Avatar sx={{ bgcolor: 'success.main' }}>{booking.professional.name.charAt(0).toUpperCase()}</Avatar>
            <Box sx={{ flexGrow: 1 }}>
              <Typography variant="body2" color="text.secondary">
                {booking.status === 'COMPLETED' ? 'Your job was done by' : 'Your professional'}
              </Typography>
              <Typography variant="h6" component="p">
                {booking.professional.name}
              </Typography>
            </Box>
            {booking.professional.phone && booking.status !== 'COMPLETED' && (
              <Button
                variant="outlined"
                startIcon={<PhoneOutlined />}
                href={`tel:${booking.professional.phone.replace(/\s/g, '')}`}
              >
                {booking.professional.phone}
              </Button>
            )}
          </CardContent>
        </Card>
      )}

      <Box sx={{ display: 'grid', gap: 3, gridTemplateColumns: { xs: '1fr', md: '2fr 1fr' }, alignItems: 'start' }}>
        <Card>
          <CardContent>
            <Stack spacing={2.5}>
              <Detail label="When">
                {formatDate(w.date)}, arrival between {formatTime(w.startTime)} and {formatTime(w.endTime)}
                <Typography variant="body2" color="text.secondary">
                  Estimated duration {formatDuration(booking.estimatedDurationMinutes)}
                </Typography>
              </Detail>
              <Detail label="Where">{formatAddress(booking.address)}</Detail>
              <Detail label="Urgency">
                {booking.urgency === 'URGENT' ? <Chip label="Urgent" color="warning" size="small" /> : 'Standard'}
              </Detail>
              <Detail label="Job description">
                <Box sx={{ whiteSpace: 'pre-wrap' }}>{booking.description}</Box>
              </Detail>
            </Stack>
          </CardContent>
        </Card>

        <Card>
          <CardContent>
            <Typography variant="overline" color="text.secondary">
              Estimated price
            </Typography>
            <Typography variant="h5" component="p" sx={{ fontWeight: 700 }}>
              {formatPriceRange(price.low, price.high)}
            </Typography>
            <Typography variant="body2" color="text.secondary">
              Estimate {formatEuro(price.total)} incl. {formatEuro(price.vat)} BTW
            </Typography>
          </CardContent>
        </Card>
      </Box>

      <CancelDialog booking={booking} open={cancelOpen} onClose={() => setCancelOpen(false)} />
    </Stack>
  )
}

function Detail({ label, children }: { label: string; children: ReactNode }) {
  return (
    <Box>
      <Typography variant="body2" color="text.secondary">
        {label}
      </Typography>
      <Box sx={{ typography: 'body1' }}>{children}</Box>
    </Box>
  )
}

function CancelDialog({ booking, open, onClose }: { booking: Booking; open: boolean; onClose: () => void }) {
  const [reason, setReason] = useState('')
  const cancel = useCancelBooking(booking.id)

  const confirm = () => cancel.mutate(reason.trim() || undefined, { onSuccess: onClose })

  return (
    <Dialog open={open} onClose={cancel.isPending ? undefined : onClose} fullWidth maxWidth="sm">
      <DialogTitle>Cancel this booking?</DialogTitle>
      <DialogContent>
        <DialogContentText sx={{ mb: 2 }}>
          {booking.service.name} on {formatDate(booking.arrivalWindow.date)}. Cancelling is free of charge before the job
          starts. This cannot be undone.
        </DialogContentText>
        <TextField
          label="Reason (optional)"
          fullWidth
          multiline
          minRows={2}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          slotProps={{ htmlInput: { maxLength: 500 } }}
        />
        {cancel.isError && (
          <Alert severity="error" sx={{ mt: 2 }}>
            {cancel.error.message}
          </Alert>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={cancel.isPending}>
          Keep booking
        </Button>
        <Button color="error" variant="contained" onClick={confirm} disabled={cancel.isPending}>
          {cancel.isPending ? 'Cancelling…' : 'Cancel booking'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
