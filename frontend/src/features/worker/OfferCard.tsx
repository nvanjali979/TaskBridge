import AccessTimeRounded from '@mui/icons-material/AccessTimeRounded'
import PlaceOutlined from '@mui/icons-material/PlaceOutlined'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Chip, { type ChipProps } from '@mui/material/Chip'
import Stack from '@mui/material/Stack'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import type { ReactNode } from 'react'
import type { OfferStatus, WorkerOffer } from '../../api/types'
import { formatDate, formatDuration, formatEuro, formatTime } from '../../lib/format'
import { ServiceIcon } from '../../lib/services'
import { formatCountdown } from '../../lib/useNow'

const STATUS: Record<OfferStatus, { label: string; color: ChipProps['color'] }> = {
  OFFERED: { label: 'New offer', color: 'secondary' },
  ACCEPTED: { label: 'Accepted', color: 'success' },
  DECLINED: { label: 'Declined', color: 'default' },
  EXPIRED: { label: 'Expired', color: 'default' },
  WITHDRAWN: { label: 'Withdrawn', color: 'default' },
}

export function OfferCard({ offer, now }: { offer: WorkerOffer; now: number }) {
  const { job, score } = offer
  const remaining = Date.parse(offer.expiresAt) - now
  const open = offer.status === 'OFFERED'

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
    <Card sx={{ borderColor: open ? 'secondary.main' : undefined, borderWidth: open ? 2 : 1 }}>
      <CardContent>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1, alignItems: 'center', mb: 1 }}>
          <ServiceIcon code={job.serviceCode} color="primary" />
          <Typography variant="subtitle1" component="h3" sx={{ fontWeight: 600, mr: 1 }}>
            {job.serviceName}
          </Typography>
          <Chip size="small" label={STATUS[offer.status].label} color={STATUS[offer.status].color} />
          {job.urgency === 'URGENT' && <Chip size="small" label="Urgent" color="warning" variant="outlined" />}
          <Box sx={{ flexGrow: 1 }} />
          <Tooltip title={breakdown} arrow>
            <Chip size="small" variant="outlined" label={`Match ${Math.round(score.total)}/100`} />
          </Tooltip>
        </Box>

        <Typography variant="body2" sx={{ mb: 1.5, display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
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
            {job.area}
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

        {open && (
          <Typography variant="body2" sx={{ mt: 2, fontWeight: 600, color: remaining > 0 ? 'secondary.dark' : 'text.secondary' }}>
            {remaining > 0 ? `Respond within ${formatCountdown(remaining)}` : 'Response time has passed'}
          </Typography>
        )}
        <Typography variant="caption" color="text.secondary" component="div" sx={{ mt: open ? 0.5 : 2 }}>
          Ref. {job.reference}
        </Typography>
      </CardContent>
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
