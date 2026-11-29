import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Divider from '@mui/material/Divider'
import LinearProgress from '@mui/material/LinearProgress'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import type { PriceEstimate, Urgency } from '../../api/types'
import { formatDuration, formatEuro, formatPriceRange } from '../../lib/format'
import { usePriceEstimate } from './hooks'

const SURCHARGE_LABEL: Record<PriceEstimate['surcharges'][number]['type'], string> = {
  URGENT: 'Urgent job',
  OUT_OF_HOURS: 'Evening window',
  WEEKEND: 'Weekend',
}

interface Props {
  serviceCode: string
  serviceName: string
  urgency: Urgency
  date?: string
  windowStart?: string
}

export function PriceSummary({ serviceCode, serviceName, urgency, date, windowStart }: Props) {
  const hasWindow = !!date && !!windowStart
  const estimate = usePriceEstimate({
    serviceCode,
    urgency,
    date: hasWindow ? date : undefined,
    windowStart: hasWindow ? windowStart : undefined,
  })

  return (
    <Card sx={{ position: { md: 'sticky' }, top: { md: 88 } }}>
      {estimate.isFetching && <LinearProgress sx={{ height: 2 }} />}
      <CardContent>
        <Typography variant="overline" color="text.secondary">
          Estimated price
        </Typography>
        {estimate.isPending ? (
          <Skeleton width="60%" height={44} />
        ) : estimate.isError ? (
          <Alert severity="warning">The price could not be calculated right now.</Alert>
        ) : (
          <PriceDetails estimate={estimate.data} serviceName={serviceName} hasWindow={hasWindow} />
        )}
      </CardContent>
    </Card>
  )
}

function PriceDetails({
  estimate,
  serviceName,
  hasWindow,
}: {
  estimate: PriceEstimate
  serviceName: string
  hasWindow: boolean
}) {
  return (
    <Stack spacing={1.5}>
      <Box>
        <Typography variant="h4" component="p" sx={{ fontWeight: 700 }}>
          {formatPriceRange(estimate.low, estimate.high)}
        </Typography>
        <Typography variant="body2" color="text.secondary">
          {serviceName} · about {formatDuration(estimate.durationMinutes)} · incl. BTW
        </Typography>
      </Box>
      <Divider />
      <Stack spacing={0.5}>
        {estimate.calloutFee > 0 && <Row label="Call-out fee" value={formatEuro(estimate.calloutFee)} />}
        <Row label={`Labour (${formatDuration(estimate.durationMinutes)})`} value={formatEuro(estimate.labour)} />
        {estimate.surcharges.map((s) => (
          <Row key={s.type} label={SURCHARGE_LABEL[s.type]} value={`× ${s.multiplier}`} />
        ))}
        <Row label="Subtotal excl. BTW" value={formatEuro(estimate.net)} />
        <Row label={`BTW ${Math.round(estimate.vatRate * 100)}%`} value={formatEuro(estimate.vat)} />
        <Row label="Estimate" value={formatEuro(estimate.total)} strong />
      </Stack>
      <Typography variant="caption" color="text.secondary">
        {hasWindow
          ? 'The final price depends on the actual time on site. You pay the professional after the job.'
          : 'Choose a date and time to include evening or weekend rates.'}
      </Typography>
    </Stack>
  )
}

function Row({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <Box sx={{ display: 'flex', justifyContent: 'space-between', gap: 2 }}>
      <Typography variant="body2" color={strong ? 'text.primary' : 'text.secondary'} sx={{ fontWeight: strong ? 600 : 400 }}>
        {label}
      </Typography>
      <Typography variant="body2" sx={{ fontWeight: strong ? 600 : 400 }}>
        {value}
      </Typography>
    </Box>
  )
}
