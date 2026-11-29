import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Navigate, Link as RouterLink, useLocation, useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { AuthCard } from './AuthCard'
import { homePathFor, useAuth } from './authContext'
import { loginSchema, type LoginValues } from './schemas'

export function LoginPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = (location.state as { from?: string } | null)?.from
  const [error, setError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginValues>({ resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' } })

  if (user) return <Navigate to={homePathFor(user.role)} replace />

  const onSubmit = handleSubmit(async (values) => {
    setError(null)
    try {
      const signedIn = await login(values.email, values.password)
      navigate(from ?? homePathFor(signedIn.role), { replace: true })
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Sign-in failed. Please try again.')
    }
  })

  return (
    <AuthCard title="Log in" subtitle="Welcome back to TaskBridge.">
      <Stack component="form" spacing={2} noValidate onSubmit={onSubmit}>
        {error && <Alert severity="error">{error}</Alert>}
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          autoFocus
          {...register('email')}
          error={!!errors.email}
          helperText={errors.email?.message}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="current-password"
          {...register('password')}
          error={!!errors.password}
          helperText={errors.password?.message}
        />
        <Button type="submit" variant="contained" size="large" disabled={isSubmitting}>
          {isSubmitting ? 'Logging in…' : 'Log in'}
        </Button>
        <Typography variant="body2" color="text.secondary" sx={{ textAlign: 'center' }}>
          New to TaskBridge?{' '}
          <Link component={RouterLink} to="/register" state={location.state}>
            Create an account
          </Link>
        </Typography>
      </Stack>
    </AuthCard>
  )
}
