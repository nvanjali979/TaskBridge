import AccessTimeRounded from '@mui/icons-material/AccessTimeRounded'
import PersonOutlineRounded from '@mui/icons-material/PersonOutlineRounded'
import PhoneOutlined from '@mui/icons-material/PhoneOutlined'
import PlaceOutlined from '@mui/icons-material/PlaceOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Chip, { type ChipProps } from '@mui/material/Chip'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { useState, type ReactNode } from 'react'
import type { WorkerOffer } from '../../api/types'
import { formatDate, formatDuration, formatEuro, formatTime } from '../../lib/format'
import { ServiceIcon } from '../../lib/services'
import { formatCountdown } from '../../lib/useNow'
import { useOfferAction, type OfferAction } from './hooks'

/** One label per situation the worker cares about. */
function statusChip(offer: WorkerOffer): { label: string; color: ChipProps['color'] } {
  switch (offer.status) {
    case 'OFFERED':
      return { label: 'New offer', color: 'secondary' }
    case 'DECLINED':
      return { label: 'Declined', color: 'default' }
    case 'EXPIRED':
      return { label: 'Expired', color: 'default' }
    case 'WITHDRAWN':
      return { label: 'Withdrawn', color: 'default' }
    case 'ACCEPTED':
      switch (offer.job.status) {
        case 'IN_PROGRESS':
          return { label: 'In progress', color: 'primary' }
        case 'COMPLETED':
          return { label: 'Completed', color: 'success' }
        case 'CANCELLED':
          return { label: 'Cancelled by customer', color: 'default' }
        default:
          return { label: 'Confirmed', color: 'success' }
      }
  }
}

export function OfferCard({ offer, now }: { offer: WorkerOffer; now: number }) {
  const { job, score } = offer
  const action = useOfferAction()
  const [declineOpen, setDeclineOpen] = useState(false)
  const remaining = Date.parse(offer.expiresAt) - now
  const open = offer.status === 'OFFERED'
  const answerable = open && remaining > 0
  const chip = statusChip(offer)

  const run = (kind: OfferAction) =>
    action.mutate({ action: kind, offerId: offer.id, bookingId: job.bookingId }, { onSuccess: () => setDeclineOpen(false) })

  const breakdown = (
    <Box sx={{ p: 0.5 }}>
      <div>Skill {score.skill}</div>
      <div>Availability {score.availability}</div>
      <div>Distance {score.distance}</div>
      <div>Rating {score.rating}</div>
      <div>Workload {score.workload}</div>
    </Box>
  )

  return (
    <Card sx={{ borderColor: answerable ? 'secondary.main' : undefined, borderWidth: answerable ? 2 : 1 }}>
      <CardContent>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1, alignItems: 'center', mb: 1 }}>
          <ServiceIcon code={job.serviceCode} color="primary" />
          <Typography variant="subtitle1" component="h3" sx={{ fontWeight: 600, mr: 1 }}>
            {job.serviceName}
          </Typography>
          <Chip size="small" label={chip.label} color={chip.color} />
          {job.urgency === 'URGENT' && <Chip size="small" label="Urgent" color="warning" variant="outlined" />}
          <Box sx={{ flexGrow: 1 }} />
          <Tooltip title={breakdown} arrow>
            <Chip size="small" variant="outlined" label={`Match ${Math.round(score.total)}/100`} />
          </Tooltip>
        </Box>

        <Typography
          variant="body2"
          sx={{ mb: 1.5, display: '-webkit-box', WebkitLineClamp: 3, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}
        >
          {job.description}
        </Typography>

        <Box sx={{ display: 'grid', gap: 1, gridTemplateColumns: { xs: '1fr', sm: 'repeat(3, 1fr)' } }}>
          <Fact icon={<AccessTimeRounded fontSize="small" />}>
            {formatDate(job.date)}, {formatTime(job.windowStart)}–{formatTime(job.windowEnd)}
            <Typography variant="caption" color="text.secondary" component="div">
              about {formatDuration(job.estimatedDurationMinutes)}
            </Typography>
          </Fact>
          <Fact icon={<PlaceOutlined fontSize="small" />}>
            {job.address ?? job.area}
            <Typography variant="caption" color="text.secondary" component="div">
              {offer.distanceKm.toFixed(1)} km from your base
            </Typography>
          </Fact>
          <Box>
            <Typography variant="body2" sx={{ fontWeight: 600 }}>
              {formatEuro(job.jobValueNet)}
            </Typography>
            <Typography variant="caption" color="text.secondary">
              estimated job value, excl. BTW
            </Typography>
          </Box>
        </Box>

        {job.customerName && (
          <Stack direction="row" spacing={3} useFlexGap sx={{ mt: 2, flexWrap: 'wrap' }}>
            <Fact icon={<PersonOutlineRounded fontSize="small" />}>{job.customerName}</Fact>
            {job.customerPhone && (
              <Fact icon={<PhoneOutlined fontSize="small" />}>
                <Link href={`tel:${job.customerPhone.replace(/\s/g, '')}`}>{job.customerPhone}</Link>
              </Fact>
            )}
          </Stack>
        )}

        {action.isError && (
          <Alert severity="warning" sx={{ mt: 2 }}>
            {action.error.message}
          </Alert>
        )}

        <Box sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 2, mt: 2 }}>
          {open && (
            <Typography variant="body2" sx={{ fontWeight: 600, color: remaining > 0 ? 'secondary.dark' : 'text.secondary' }}>
              {remaining > 0 ? `Respond within ${formatCountdown(remaining)}` : 'Response time has passed'}
            </Typography>
          )}
          <Box sx={{ flexGrow: 1 }} />
          {answerable && (
            <>
              <Button variant="outlined" color="inherit" onClick={() => setDeclineOpen(true)} disabled={action.isPending}>
                Decline
              </Button>
              <Button variant="contained" onClick={() => run('accept')} disabled={action.isPending}>
                {action.isPending ? 'Accepting…' : 'Accept job'}
              </Button>
            </>
          )}
          {offer.status === 'ACCEPTED' && job.status === 'CONFIRMED' && (
            <Button variant="contained" onClick={() => run('start')} disabled={action.isPending}>
              Start job
            </Button>
          )}
          {offer.status === 'ACCEPTED' && job.status === 'IN_PROGRESS' && (
            <Button variant="contained" color="success" onClick={() => run('complete')} disabled={action.isPending}>
              Mark as completed
            </Button>
          )}
        </Box>
        <Typography variant="caption" color="text.secondary" component="div" sx={{ mt: 1 }}>
          Ref. {job.reference}
        </Typography>
      </CardContent>

      <Dialog open={declineOpen} onClose={() => setDeclineOpen(false)}>
        <DialogTitle>Decline this job?</DialogTitle>
        <DialogContent>
          <DialogContentText>
            {job.serviceName} on {formatDate(job.date)}. The job will be offered to another professional and cannot be
            offered to you again.
          </DialogContentText>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDeclineOpen(false)}>Keep offer</Button>
          <Button color="error" variant="contained" onClick={() => run('decline')} disabled={action.isPending}>
            Decline
          </Button>
        </DialogActions>
      </Dialog>
    </Card>
  )
}

function Fact({ icon, children }: { icon: ReactNode; children: ReactNode }) {
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: 'flex-start', color: 'text.primary' }}>
      <Box sx={{ color: 'text.secondary', mt: '2px' }}>{icon}</Box>
      <Typography variant="body2" component="div">
        {children}
      </Typography>
    </Stack>
  )
}
