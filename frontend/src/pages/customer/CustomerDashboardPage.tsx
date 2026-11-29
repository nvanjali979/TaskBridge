import AddRounded from '@mui/icons-material/AddRounded'
import EventNoteOutlined from '@mui/icons-material/EventNoteOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardActionArea from '@mui/material/CardActionArea'
import CardContent from '@mui/material/CardContent'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import type { Booking } from '../../api/types'
import { EmptyState } from '../../components/EmptyState'
import { PageHeader } from '../../components/PageHeader'
import { useAuth } from '../../features/auth/authContext'
import { BookingStatusChip } from '../../features/booking/BookingStatusChip'
import { useBookings } from '../../features/booking/hooks'
import { formatAddress, formatDate, formatPriceRange, formatTime } from '../../lib/format'
import { ServiceIcon } from '../../lib/services'

export function CustomerDashboardPage() {
  const { user } = useAuth()
  const bookings = useBookings()
  const firstName = user?.fullName.split(' ')[0]

  const bookButton = (
    <Button component={RouterLink} to="/customer/book" variant="contained" startIcon={<AddRounded />}>
      Book a service
    </Button>
  )

  return (
    <>
      <PageHeader title="My bookings" subtitle={`Hi ${firstName}, here are your service requests.`} action={bookButton} />
      {bookings.isPending ? (
        <Stack spacing={2}>
          {[0, 1, 2].map((i) => (
            <Skeleton key={i} variant="rounded" height={96} />
          ))}
        </Stack>
      ) : bookings.isError ? (
        <Alert severity="error">Your bookings could not be loaded: {bookings.error.message}</Alert>
      ) : bookings.data.length === 0 ? (
        <EmptyState
          icon={EventNoteOutlined}
          title="No bookings yet"
          text="When you book a service, you can follow its status here, from matching to completion."
          action={bookButton}
        />
      ) : (
        <Stack spacing={2}>
          {bookings.data.map((booking) => (
            <BookingCard key={booking.id} booking={booking} />
          ))}
        </Stack>
      )}
    </>
  )
}

function BookingCard({ booking }: { booking: Booking }) {
  const w = booking.arrivalWindow
  return (
    <Card>
      <CardActionArea component={RouterLink} to={`/customer/bookings/${booking.id}`}>
        <CardContent sx={{ display: 'flex', gap: 2, alignItems: 'center' }}>
          <ServiceIcon code={booking.service.code} color="primary" sx={{ display: { xs: 'none', sm: 'block' } }} />
          <Box sx={{ flexGrow: 1, minWidth: 0 }}>
            <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
              <Typography variant="subtitle1" component="h2" sx={{ fontWeight: 600 }}>
                {booking.service.name}
              </Typography>
              <BookingStatusChip status={booking.status} />
            </Stack>
            <Typography variant="body2" color="text.secondary">
              {formatDate(w.date)} · {formatTime(w.startTime)}–{formatTime(w.endTime)}
            </Typography>
            <Typography variant="body2" color="text.secondary" noWrap>
              {formatAddress(booking.address)}
            </Typography>
          </Box>
          <Box sx={{ textAlign: 'right', flexShrink: 0 }}>
            <Typography variant="body2" sx={{ fontWeight: 600 }}>
              {formatPriceRange(booking.price.low, booking.price.high)}
            </Typography>
            <Typography variant="caption" color="text.secondary">
              {booking.reference}
            </Typography>
          </Box>
        </CardContent>
      </CardActionArea>
    </Card>
  )
}
