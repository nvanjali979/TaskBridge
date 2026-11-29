import { zodResolver } from '@hookform/resolvers/zod'
import ArrowBackRounded from '@mui/icons-material/ArrowBackRounded'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Checkbox from '@mui/material/Checkbox'
import Divider from '@mui/material/Divider'
import FormControlLabel from '@mui/material/FormControlLabel'
import FormHelperText from '@mui/material/FormHelperText'
import Link from '@mui/material/Link'
import MenuItem from '@mui/material/MenuItem'
import Slider from '@mui/material/Slider'
import Stack from '@mui/material/Stack'
import Switch from '@mui/material/Switch'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState, type ReactNode } from 'react'
import { Controller, FormProvider, useForm, useWatch } from 'react-hook-form'
import { Link as RouterLink, useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { FEATURES } from '../../config/features'
import type { Service, WorkerProfileDetail } from '../../api/types'
import { AddressFields } from '../../components/AddressFields'
import { PageHeader } from '../../components/PageHeader'
import { PageLoader } from '../../components/PageLoader'
import { ServiceIcon } from '../../lib/services'
import { useServices } from '../booking/hooks'
import { useVerifiedAddress } from '../booking/useVerifiedAddress'
import { useSaveWorkerProfile, useWorkerProfile } from './hooks'
import {
  DAY_NAMES,
  EXPERIENCE_LABEL,
  TIME_OPTIONS,
  toFormValues,
  toRequest,
  workerProfileSchema,
  type WorkerProfileFormValues,
} from './profileSchema'

export function WorkerProfilePage() {
  const profile = useWorkerProfile()
  const services = useServices()

  if (profile.isPending || services.isPending) return <PageLoader />
  if (profile.isError || services.isError) {
    return <Alert severity="error">Your profile could not be loaded: {(profile.error ?? services.error)?.message}</Alert>
  }
  return <WorkerProfileForm profile={profile.data} services={services.data} />
}

function WorkerProfileForm({ profile, services }: { profile: WorkerProfileDetail; services: Service[] }) {
  const navigate = useNavigate()
  const save = useSaveWorkerProfile()
  const [error, setError] = useState<string | null>(null)

  const form = useForm<WorkerProfileFormValues>({
    resolver: zodResolver(workerProfileSchema),
    defaultValues: toFormValues(profile, services),
  })
  const { control, register, handleSubmit, setError: setFieldError, formState } = form
  const { errors } = formState
  const [postcode, houseNumber, addition, skills, hours] = useWatch({
    control,
    name: ['postcode', 'houseNumber', 'addition', 'skills', 'hours'],
  })
  const lookup = useVerifiedAddress(postcode, houseNumber, addition)

  const onSubmit = handleSubmit((values) => {
    setError(null)
    if (!lookup.data) {
      setFieldError('houseNumber', { message: 'Check your address: we could not verify it yet' })
      return
    }
    save.mutate(toRequest(values), {
      onSuccess: () => navigate('/worker', { replace: true, state: { profileSaved: true } }),
      onError: (e) => {
        if (e instanceof ApiError && (e.fieldErrors.houseNumber || e.fieldErrors.postcode)) {
          if (e.fieldErrors.postcode) setFieldError('postcode', { message: e.fieldErrors.postcode })
          if (e.fieldErrors.houseNumber) setFieldError('houseNumber', { message: e.fieldErrors.houseNumber })
        }
        setError(e instanceof ApiError ? (Object.values(e.fieldErrors)[0] ?? e.message) : e.message)
      },
    })
  })

  const skillsError = errors.skills?.message ?? errors.skills?.root?.message
  const hoursError = errors.hours?.message ?? errors.hours?.root?.message

  return (
    <>
      {profile.complete && (
        <Link component={RouterLink} to="/worker" underline="hover" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5, mb: 2 }}>
          <ArrowBackRounded fontSize="small" /> My jobs
        </Link>
      )}
      <PageHeader
        title={profile.complete ? 'Your professional profile' : 'Set up your profile'}
        subtitle={
          FEATURES.jobOffers
            ? 'We use this to offer you jobs that match your skills, area and hours.'
            : 'The services you offer, and where and when you work.'
        }
      />

      <FormProvider {...form}>
        <Stack component="form" spacing={3} noValidate onSubmit={onSubmit}>
          <Section title="Services you offer" subtitle="Tick each service and choose your experience level.">
            <Stack divider={<Divider flexItem />} spacing={1.5}>
              {skills.map((skill, index) => (
                <Box key={skill.serviceCode}>
                  <Box sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 2 }}>
                    <Controller
                      name={`skills.${index}.enabled`}
                      control={control}
                      render={({ field }) => (
                        <FormControlLabel
                          sx={{ flex: '1 1 220px', m: 0 }}
                          control={<Checkbox checked={field.value} onChange={(e) => field.onChange(e.target.checked)} />}
                          label={
                            <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                              <ServiceIcon code={skill.serviceCode} fontSize="small" color="primary" />
                              <span>{skill.name}</span>
                            </Stack>
                          }
                        />
                      )}
                    />
                    {skill.enabled && (
                      <Controller
                        name={`skills.${index}.experienceLevel`}
                        control={control}
                        render={({ field }) => (
                          <TextField select size="small" label="Experience" {...field} sx={{ minWidth: 220 }}>
                            {Object.entries(EXPERIENCE_LABEL).map(([value, label]) => (
                              <MenuItem key={value} value={value}>
                                {label}
                              </MenuItem>
                            ))}
                          </TextField>
                        )}
                      />
                    )}
                  </Box>
                  {skill.enabled && skill.requiresCertification && (
                    <TextField
                      size="small"
                      label="Certification number"
                      placeholder="e.g. your CO-safety certificate number"
                      {...register(`skills.${index}.certificationRef`)}
                      error={!!errors.skills?.[index]?.certificationRef}
                      helperText={
                        errors.skills?.[index]?.certificationRef?.message ?? 'Required by law for this type of work'
                      }
                      sx={{ mt: 1.5, ml: { sm: 6 }, maxWidth: 360 }}
                      fullWidth
                    />
                  )}
                </Box>
              ))}
            </Stack>
            {skillsError && <FormHelperText error>{skillsError}</FormHelperText>}
          </Section>

          <Section title="Where you work" subtitle="Your base address is never shown to customers.">
            <AddressFields lookup={lookup} />
            <Box sx={{ display: 'grid', gap: 4, gridTemplateColumns: { xs: '1fr', sm: '2fr 1fr' }, mt: 1 }}>
              <Controller
                name="maxTravelKm"
                control={control}
                render={({ field }) => (
                  <Box>
                    <Typography variant="body2" gutterBottom id="travel-label">
                      Travel up to <strong>{field.value} km</strong> from your base
                    </Typography>
                    <Slider
                      aria-labelledby="travel-label"
                      min={1}
                      max={50}
                      marks={[{ value: 5, label: '5' }, { value: 15, label: '15' }, { value: 30, label: '30' }, { value: 50, label: '50 km' }]}
                      value={field.value}
                      onChange={(_, value) => field.onChange(value as number)}
                    />
                  </Box>
                )}
              />
              <Controller
                name="maxDailyJobs"
                control={control}
                render={({ field }) => (
                  <TextField select label="Jobs per day, at most" {...field} onChange={(e) => field.onChange(Number(e.target.value))}>
                    {Array.from({ length: 10 }, (_, i) => i + 1).map((n) => (
                      <MenuItem key={n} value={n}>
                        {n}
                      </MenuItem>
                    ))}
                  </TextField>
                )}
              />
            </Box>
          </Section>

          <Section title="When you work" subtitle="You only get offers whose arrival window falls within these hours (Dutch time).">
            <Stack spacing={1.5}>
              {hours.map((day, index) => (
                <Box key={day.dayOfWeek} sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 2 }}>
                  <Controller
                    name={`hours.${index}.enabled`}
                    control={control}
                    render={({ field }) => (
                      <FormControlLabel
                        sx={{ width: 160, m: 0 }}
                        control={<Switch checked={field.value} onChange={(e) => field.onChange(e.target.checked)} />}
                        label={DAY_NAMES[index]}
                      />
                    )}
                  />
                  {day.enabled ? (
                    <>
                      <TimeSelect name={`hours.${index}.start`} label="From" />
                      <TimeSelect
                        name={`hours.${index}.end`}
                        label="To"
                        error={errors.hours?.[index]?.end?.message}
                      />
                    </>
                  ) : (
                    <Typography variant="body2" color="text.secondary">
                      Not working
                    </Typography>
                  )}
                </Box>
              ))}
            </Stack>
            {hoursError && <FormHelperText error>{hoursError}</FormHelperText>}
          </Section>

          {error && <Alert severity="error">{error}</Alert>}
          <Box>
            <Button type="submit" variant="contained" size="large" disabled={save.isPending}>
              {save.isPending ? 'Saving…' : profile.complete ? 'Save changes' : FEATURES.jobOffers ? 'Save and start receiving jobs' : 'Save profile'}
            </Button>
          </Box>
        </Stack>
      </FormProvider>
    </>
  )
}

function Section({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <Card>
      <CardContent sx={{ p: { xs: 2, sm: 3 } }}>
        <Typography variant="h6" component="h2">
          {title}
        </Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2.5 }}>
          {subtitle}
        </Typography>
        {children}
      </CardContent>
    </Card>
  )
}

function TimeSelect({ name, label, error }: { name: `hours.${number}.start` | `hours.${number}.end`; label: string; error?: string }) {
  return (
    <Controller<WorkerProfileFormValues, typeof name>
      name={name}
      render={({ field }) => (
        <TextField select size="small" label={label} {...field} error={!!error} helperText={error} sx={{ width: 120 }}>
          {TIME_OPTIONS.map((t) => (
            <MenuItem key={t} value={t}>
              {t}
            </MenuItem>
          ))}
        </TextField>
      )}
    />
  )
}
