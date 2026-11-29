import CheckCircleOutlineOutlined from '@mui/icons-material/CheckCircleOutlineOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import CircularProgress from '@mui/material/CircularProgress'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useFormContext } from 'react-hook-form'
import { ApiError } from '../../../api/client'
import type { GeocodedAddress } from '../../../api/types'
import { formatAddress } from '../../../lib/format'
import type { BookingFormValues } from '../schemas'

interface Props {
  lookup: {
    isFetching: boolean
    data: GeocodedAddress | undefined
    error: Error | null
    ready: boolean
  }
}

export function AddressStep({ lookup }: Props) {
  const {
    register,
    formState: { errors },
  } = useFormContext<BookingFormValues>()

  const lookupError =
    lookup.error instanceof ApiError
      ? (lookup.error.fieldErrors.houseNumber ?? lookup.error.fieldErrors.postcode ?? lookup.error.message)
      : lookup.error?.message

  return (
    <Stack spacing={3}>
      <Typography color="text.secondary">Where should the professional come? We use the official Dutch address register.</Typography>
      <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr 1fr', sm: '2fr 1fr 1fr' } }}>
        <TextField
          label="Postcode"
          placeholder="1012 AB"
          autoComplete="postal-code"
          autoFocus
          {...register('postcode')}
          error={!!errors.postcode}
          helperText={errors.postcode?.message}
          sx={{ gridColumn: { xs: '1 / -1', sm: 'auto' } }}
          slotProps={{ htmlInput: { maxLength: 7, style: { textTransform: 'uppercase' } } }}
        />
        <TextField
          label="House number"
          inputMode="numeric"
          {...register('houseNumber')}
          error={!!errors.houseNumber}
          helperText={errors.houseNumber?.message}
          slotProps={{ htmlInput: { maxLength: 5 } }}
        />
        <TextField
          label="Addition"
          placeholder="A, 2, bis"
          {...register('addition')}
          error={!!errors.addition}
          helperText={errors.addition?.message ?? 'Optional'}
          slotProps={{ htmlInput: { maxLength: 10 } }}
        />
      </Box>

      <Box aria-live="polite" sx={{ minHeight: 56 }}>
        {!lookup.ready ? null : lookup.isFetching ? (
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', color: 'text.secondary' }}>
            <CircularProgress size={18} />
            <Typography variant="body2">Checking address…</Typography>
          </Stack>
        ) : lookup.data ? (
          <Alert icon={<CheckCircleOutlineOutlined />} severity="success">
            {formatAddress(lookup.data)}
          </Alert>
        ) : lookupError ? (
          <Alert severity="error">{lookupError}</Alert>
        ) : null}
      </Box>
    </Stack>
  )
}
