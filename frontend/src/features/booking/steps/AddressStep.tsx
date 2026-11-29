import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { AddressFields } from '../../../components/AddressFields'
import type { VerifiedAddress } from '../useVerifiedAddress'

export function AddressStep({ lookup }: { lookup: VerifiedAddress }) {
  return (
    <Stack spacing={3}>
      <Typography color="text.secondary">
        Where should the professional come? We use the official Dutch address register.
      </Typography>
      <AddressFields lookup={lookup} autoFocus />
    </Stack>
  )
}
