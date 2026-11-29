import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import FormHelperText from '@mui/material/FormHelperText'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import ToggleButton from '@mui/material/ToggleButton'
import Typography from '@mui/material/Typography'
import { useEffect } from 'react'
import { Controller, useFormContext, useWatch } from 'react-hook-form'
import { addDays, isWindowTooSoon, LEAD_TIME_HOURS, MAX_DAYS_AHEAD, todayInAmsterdam } from '../../../lib/dates'
import { formatTime } from '../../../lib/format'
import { useArrivalWindows } from '../hooks'
import type { BookingFormValues } from '../schemas'

export function ScheduleStep() {
  const {
    register,
    control,
    setValue,
    getValues,
    formState: { errors },
  } = useFormContext<BookingFormValues>()
  const windows = useArrivalWindows()
  const [date, urgency] = useWatch({ control, name: ['date', 'urgency'] })
  const today = todayInAmsterdam()

  // Clear a chosen window that is no longer bookable after changing the date or urgency.
  useEffect(() => {
    const current = getValues('windowStart')
    if (current && date && isWindowTooSoon(date, current, urgency)) {
      setValue('windowStart', '')
    }
  }, [date, urgency, getValues, setValue])

  return (
    <Stack spacing={3}>
      <TextField
        label="Date"
        type="date"
        {...register('date')}
        error={!!errors.date}
        helperText={errors.date?.message}
        slotProps={{
          inputLabel: { shrink: true },
          htmlInput: { min: today, max: addDays(today, MAX_DAYS_AHEAD) },
        }}
        sx={{ maxWidth: 260 }}
      />

      <Box>
        <Typography variant="subtitle2">Arrival window</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
          The professional arrives within the window you choose (Dutch time).
        </Typography>
        {windows.isPending ? (
          <Skeleton variant="rounded" height={56} />
        ) : windows.isError ? (
          <Alert severity="error">Arrival windows could not be loaded.</Alert>
        ) : (
          <Controller
            name="windowStart"
            control={control}
            render={({ field }) => (
              <Box
                role="radiogroup"
                aria-label="Arrival window"
                sx={{ display: 'grid', gap: 1, gridTemplateColumns: { xs: 'repeat(2, 1fr)', sm: 'repeat(3, 1fr)' } }}
              >
                {windows.data.map((w) => {
                  const disabled = !date || isWindowTooSoon(date, w.start, urgency)
                  return (
                    <ToggleButton
                      key={w.start}
                      value={w.start}
                      role="radio"
                      aria-checked={field.value === w.start}
                      selected={field.value === w.start}
                      disabled={disabled}
                      color="primary"
                      onChange={() => field.onChange(w.start)}
                      sx={{ flexDirection: 'column', py: 1 }}
                    >
                      <span>
                        {formatTime(w.start)}–{formatTime(w.end)}
                      </span>
                      {w.outOfHours && (
                        <Typography variant="caption" color="text.secondary">
                          Evening rate
                        </Typography>
                      )}
                    </ToggleButton>
                  )
                })}
              </Box>
            )}
          />
        )}
        {errors.windowStart && <FormHelperText error>{errors.windowStart.message}</FormHelperText>}
        {!date && <FormHelperText>Choose a date first.</FormHelperText>}
        {date && urgency === 'STANDARD' && (
          <FormHelperText>
            Windows starting within {LEAD_TIME_HOURS.STANDARD} hours are only available for urgent jobs.
          </FormHelperText>
        )}
      </Box>
    </Stack>
  )
}
