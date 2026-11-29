import { zodResolver } from '@hookform/resolvers/zod'
import ArrowBackRounded from '@mui/icons-material/ArrowBackRounded'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import Step from '@mui/material/Step'
import StepLabel from '@mui/material/StepLabel'
import Stepper from '@mui/material/Stepper'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { FormProvider, useForm, useWatch } from 'react-hook-form'
import { Link as RouterLink, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { PageHeader } from '../../components/PageHeader'
import { PageLoader } from '../../components/PageLoader'
import { useDebouncedValue } from '../../lib/useDebouncedValue'
import { bookingApi } from './bookingApi'
import { bookingKeys, useAddressLookup, useArrivalWindows, useService } from './hooks'
import { PriceSummary } from './PriceSummary'
import {
  bookingSchema,
  normalisePostcode,
  POSTCODE_PATTERN,
  STEP_FIELDS,
  stepForServerField,
  type BookingField,
  type BookingFormValues,
} from './schemas'
import { AddressStep } from './steps/AddressStep'
import { DetailsStep } from './steps/DetailsStep'
import { ReviewStep } from './steps/ReviewStep'
import { ScheduleStep } from './steps/ScheduleStep'

const STEPS = ['Job details', 'Date & time', 'Address', 'Review']

export function BookingWizardPage() {
  const { serviceCode = '' } = useParams()
  const service = useService(serviceCode)

  if (service.isPending) return <PageLoader />
  if (service.isError) {
    return (
      <Alert severity="error" action={<Button component={RouterLink} to="/customer/book">All services</Button>}>
        {service.error instanceof ApiError && service.error.status === 404
          ? 'This service is not available.'
          : `The service could not be loaded: ${service.error.message}`}
      </Alert>
    )
  }
  return <BookingWizard serviceCode={service.data.code} serviceName={service.data.name} />
}

function BookingWizard({ serviceCode, serviceName }: { serviceCode: string; serviceName: string }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [step, setStep] = useState(0)
  const [submitError, setSubmitError] = useState<string | null>(null)
  // One key per booking attempt: a double click or a retry after a network error never creates a duplicate.
  const [idempotencyKey] = useState(() => crypto.randomUUID())

  const form = useForm<BookingFormValues>({
    resolver: zodResolver(bookingSchema),
    mode: 'onTouched',
    defaultValues: { description: '', urgency: 'STANDARD', date: '', windowStart: '', postcode: '', houseNumber: '', addition: '' },
  })
  const { control, trigger, handleSubmit, setError } = form
  const [urgency, date, windowStart, postcode, houseNumber, addition] = useWatch({
    control,
    name: ['urgency', 'date', 'windowStart', 'postcode', 'houseNumber', 'addition'],
  })

  // Address lookup runs as the customer types (debounced), once postcode and number look valid.
  const addressInput = useDebouncedValue(
    {
      postcode: POSTCODE_PATTERN.test(postcode.trim()) ? normalisePostcode(postcode) : '',
      houseNumber: /^[1-9][0-9]{0,4}$/.test(houseNumber.trim()) ? Number(houseNumber.trim()) : null,
      addition: addition.trim().toUpperCase(),
    },
    400,
  )
  const lookup = useAddressLookup(addressInput.postcode, addressInput.houseNumber, addressInput.addition)
  const lookupReady = addressInput.postcode !== '' && addressInput.houseNumber !== null
  const windows = useArrivalWindows()
  const windowEnd = windows.data?.find((w) => w.start === windowStart)?.end

  const create = useMutation({
    mutationFn: (values: BookingFormValues) =>
      bookingApi.create(idempotencyKey, {
        serviceCode,
        description: values.description.trim(),
        urgency: values.urgency,
        date: values.date,
        windowStart: values.windowStart,
        address: {
          postcode: normalisePostcode(values.postcode),
          houseNumber: Number(values.houseNumber),
          addition: values.addition.trim() || undefined,
        },
      }),
    onSuccess: (booking) => {
      queryClient.setQueryData(bookingKeys.detail(booking.id), booking)
      void queryClient.invalidateQueries({ queryKey: bookingKeys.all, exact: true })
      navigate(`/customer/bookings/${booking.id}`, { replace: true, state: { justCreated: true } })
    },
    onError: (error) => {
      if (error instanceof ApiError && Object.keys(error.fieldErrors).length > 0) {
        const entries = Object.entries(error.fieldErrors)
        for (const [field, message] of entries) {
          const name = (field.startsWith('address.') ? field.slice(8) : field) as BookingField
          setError(name, { message })
        }
        setStep(stepForServerField(entries[0]![0]))
        setSubmitError('Please correct the highlighted field.')
      } else {
        setSubmitError(error.message)
      }
    },
  })

  const next = async () => {
    const valid = await trigger(STEP_FIELDS[step], { shouldFocus: true })
    if (!valid) return
    if (step === 2 && !lookup.data) return // the address must be verified before review
    setStep((s) => s + 1)
  }

  const submit = handleSubmit((values) => {
    setSubmitError(null)
    create.mutate(values)
  })

  return (
    <>
      <Link component={RouterLink} to="/customer/book" underline="hover" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5, mb: 2 }}>
        <ArrowBackRounded fontSize="small" /> All services
      </Link>
      <PageHeader title={`Book ${serviceName.toLowerCase()}`} subtitle="Tell us about the job. It takes about a minute." />

      <Box sx={{ display: 'grid', gap: 3, gridTemplateColumns: { xs: '1fr', md: '2fr 1fr' }, alignItems: 'start' }}>
        <Card>
          <CardContent sx={{ p: { xs: 2, sm: 4 } }}>
            <Stepper activeStep={step} alternativeLabel sx={{ mb: 4 }}>
              {STEPS.map((label) => (
                <Step key={label}>
                  <StepLabel>{label}</StepLabel>
                </Step>
              ))}
            </Stepper>

            <FormProvider {...form}>
              <Box component="form" noValidate onSubmit={(e) => { e.preventDefault(); if (step === 3) void submit() }}>
                {step === 0 && <DetailsStep serviceName={serviceName} />}
                {step === 1 && <ScheduleStep />}
                {step === 2 && (
                  <AddressStep
                    lookup={{ isFetching: lookup.isFetching, data: lookup.data, error: lookup.error, ready: lookupReady }}
                  />
                )}
                {step === 3 && <ReviewStep serviceName={serviceName} address={lookup.data} windowEnd={windowEnd} />}

                {submitError && (
                  <Alert severity="error" sx={{ mt: 3 }}>
                    {submitError}
                  </Alert>
                )}

                <Stack direction="row" spacing={2} sx={{ mt: 4, justifyContent: 'space-between' }}>
                  <Button onClick={() => setStep((s) => s - 1)} disabled={step === 0 || create.isPending}>
                    Back
                  </Button>
                  {step < 3 ? (
                    <Button variant="contained" onClick={() => void next()} disabled={step === 2 && !lookup.data}>
                      Continue
                    </Button>
                  ) : (
                    <Button type="submit" variant="contained" size="large" disabled={create.isPending}>
                      {create.isPending ? 'Sending request…' : 'Request booking'}
                    </Button>
                  )}
                </Stack>
              </Box>
            </FormProvider>
          </CardContent>
        </Card>

        <PriceSummary
          serviceCode={serviceCode}
          serviceName={serviceName}
          urgency={urgency}
          date={date || undefined}
          windowStart={windowStart || undefined}
        />
      </Box>
    </>
  )
}
