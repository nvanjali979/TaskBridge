import Box from '@mui/material/Box'
import Chip from '@mui/material/Chip'
import Divider from '@mui/material/Divider'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Fragment, type ReactNode } from 'react'
import { useFormContext } from 'react-hook-form'
import type { GeocodedAddress } from '../../../api/types'
import { formatAddress, formatDate, formatTime } from '../../../lib/format'
import type { BookingFormValues } from '../schemas'

export function ReviewStep({
  serviceName,
  address,
  windowEnd,
}: {
  serviceName: string
  address: GeocodedAddress | undefined
  windowEnd: string | undefined
}) {
  const { getValues } = useFormContext<BookingFormValues>()
  const values = getValues()

  const rows: [string, ReactNode][] = [
    ['Service', serviceName],
    [
      'Urgency',
      values.urgency === 'URGENT' ? <Chip key="urgency" label="Urgent" color="warning" size="small" /> : 'Standard',
    ],
    [
      'When',
      `${formatDate(values.date)}, arrival ${formatTime(values.windowStart)}${windowEnd ? `–${formatTime(windowEnd)}` : ''}`,
    ],
    ['Where', address ? formatAddress(address) : '—'],
    [
      'Job description',
      <Box key="description" sx={{ whiteSpace: 'pre-wrap' }}>
        {values.description.trim()}
      </Box>,
    ],
  ]

  return (
    <Stack spacing={2}>
      <Typography color="text.secondary">Check your request. You can cancel free of charge until the job starts.</Typography>
      <Box
        component="dl"
        sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '160px 1fr' }, columnGap: 2, rowGap: 1, m: 0 }}
      >
        {rows.map(([label, value], index) => (
          <Fragment key={label}>
            {index > 0 && <Divider sx={{ gridColumn: '1 / -1' }} />}
            <Typography component="dt" variant="body2" color="text.secondary">
              {label}
            </Typography>
            <Typography component="dd" variant="body2" sx={{ m: 0 }}>
              {value}
            </Typography>
          </Fragment>
        ))}
      </Box>
    </Stack>
  )
}
