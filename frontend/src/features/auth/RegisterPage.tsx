import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import ToggleButton from '@mui/material/ToggleButton'
import ToggleButtonGroup from '@mui/material/ToggleButtonGroup'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { Navigate, Link as RouterLink, useLocation, useNavigate, useSearchParams } from 'react-router'
import { ApiError } from '../../api/client'
import { AuthCard } from './AuthCard'
import { homePathFor, useAuth } from './authContext'
import { registerSchema, type RegisterValues } from './schemas'

const FIELDS = ['fullName', 'email', 'password', 'phone'] as const

export function RegisterPage() {
  const { user, register: registerAccount } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = (location.state as { from?: string } | null)?.from
  const [params] = useSearchParams()
  const [error, setError] = useState<string | null>(null)

  const {
    register,
    control,
    handleSubmit,
    setError: setFieldError,
    formState: { errors, isSubmitting },
  } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      accountType: params.get('as') === 'worker' ? 'worker' : 'customer',
      fullName: '',
      email: '',
      password: '',
      phone: '',
    },
  })
  const isWorker = useWatch({ control, name: 'accountType' }) === 'worker'

  if (user) return <Navigate to={homePathFor(user.role)} replace />

  const onSubmit = handleSubmit(async ({ accountType, phone, ...rest }) => {
    setError(null)
    try {
      const created = await registerAccount(accountType, { ...rest, phone: phone || undefined })
      // Return to the page that required sign-in (e.g. the booking form), if it belongs to this role.
      const target = from?.startsWith(homePathFor(created.role)) ? from : homePathFor(created.role)
      navigate(target, { replace: true })
    } catch (e) {
      if (!(e instanceof ApiError)) {
        setError('Registration failed. Please try again.')
        return
      }
      const fieldErrors = Object.entries(e.fieldErrors).filter(([field]) =>
        (FIELDS as readonly string[]).includes(field),
      )
      fieldErrors.forEach(([field, message]) =>
        setFieldError(field as (typeof FIELDS)[number], { message: `${message}` }),
      )
      if (fieldErrors.length === 0) setError(e.message)
    }
  })

  return (
    <AuthCard title="Create your account" subtitle="Book trusted professionals, or offer your services.">
      <Stack component="form" spacing={2} noValidate onSubmit={onSubmit}>
        {error && <Alert severity="error">{error}</Alert>}
        <Controller
          name="accountType"
          control={control}
          render={({ field }) => (
            <ToggleButtonGroup
              exclusive
              fullWidth
              color="primary"
              value={field.value}
              onChange={(_, value) => value && field.onChange(value)}
              aria-label="Account type"
            >
              <ToggleButton value="customer">I need a service</ToggleButton>
              <ToggleButton value="worker">I offer services</ToggleButton>
            </ToggleButtonGroup>
          )}
        />
        <TextField
          label="Full name"
          autoComplete="name"
          {...register('fullName')}
          error={!!errors.fullName}
          helperText={errors.fullName?.message}
        />
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          {...register('email')}
          error={!!errors.email}
          helperText={errors.email?.message}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="new-password"
          {...register('password')}
          error={!!errors.password}
          helperText={errors.password?.message ?? 'At least 8 characters'}
        />
        <TextField
          label={isWorker ? 'Phone number' : 'Phone number (optional)'}
          type="tel"
          autoComplete="tel"
          {...register('phone')}
          error={!!errors.phone}
          helperText={errors.phone?.message}
        />
        {/* Worker verification is switched off (taskbridge.workers.require-verification=false).
            Restore this note when it is switched back on:
        {isWorker && (
          <Alert severity="info">
            New professional accounts are verified by our team before you receive job offers.
          </Alert>
        )} */}
        <Button type="submit" variant="contained" size="large" disabled={isSubmitting}>
          {isSubmitting ? 'Creating account…' : 'Create account'}
        </Button>
        <Typography variant="body2" color="text.secondary" sx={{ textAlign: 'center' }}>
          Already have an account?{' '}
          <Link component={RouterLink} to="/login" state={location.state}>
            Log in
          </Link>
        </Typography>
      </Stack>
    </AuthCard>
  )
}
