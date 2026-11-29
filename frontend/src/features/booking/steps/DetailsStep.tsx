import BoltOutlined from '@mui/icons-material/BoltOutlined'
import EventAvailableOutlined from '@mui/icons-material/EventAvailableOutlined'
import Box from '@mui/material/Box'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import ToggleButton from '@mui/material/ToggleButton'
import ToggleButtonGroup from '@mui/material/ToggleButtonGroup'
import Typography from '@mui/material/Typography'
import { Controller, useFormContext, useWatch } from 'react-hook-form'
import type { BookingFormValues } from '../schemas'

const MAX_DESCRIPTION = 2000

export function DetailsStep({ serviceName }: { serviceName: string }) {
  const {
    register,
    control,
    formState: { errors },
  } = useFormContext<BookingFormValues>()
  const description = useWatch({ control, name: 'description' })

  return (
    <Stack spacing={3}>
      <TextField
        label={`What do you need help with? (${serviceName})`}
        placeholder="E.g. The kitchen tap has been dripping for a week. The sink cabinet is wet underneath."
        multiline
        minRows={4}
        autoFocus
        {...register('description')}
        error={!!errors.description}
        helperText={errors.description?.message ?? `${description.length}/${MAX_DESCRIPTION} · Include anything the professional should bring or know.`}
        slotProps={{ htmlInput: { maxLength: MAX_DESCRIPTION } }}
      />
      <Box>
        <Typography variant="subtitle2" gutterBottom>
          How soon do you need it?
        </Typography>
        <Controller
          name="urgency"
          control={control}
          render={({ field }) => (
            <ToggleButtonGroup
              exclusive
              fullWidth
              color="primary"
              value={field.value}
              onChange={(_, value) => value && field.onChange(value)}
              aria-label="Urgency"
            >
              <ToggleButton value="STANDARD" sx={{ flexDirection: 'column', py: 1.5 }}>
                <EventAvailableOutlined sx={{ mb: 0.5 }} />
                <span>Standard</span>
                <Typography variant="caption" color="text.secondary">
                  From 12 hours ahead
                </Typography>
              </ToggleButton>
              <ToggleButton value="URGENT" sx={{ flexDirection: 'column', py: 1.5 }}>
                <BoltOutlined sx={{ mb: 0.5 }} />
                <span>Urgent</span>
                <Typography variant="caption" color="text.secondary">
                  As soon as possible · surcharge
                </Typography>
              </ToggleButton>
            </ToggleButtonGroup>
          )}
        />
      </Box>
    </Stack>
  )
}
