import EditOutlined from '@mui/icons-material/EditOutlined'
import TaskAltOutlined from '@mui/icons-material/TaskAltOutlined'
import WorkOutlineOutlined from '@mui/icons-material/WorkOutlineOutlined'
import Alert from '@mui/material/Alert'
import AlertTitle from '@mui/material/AlertTitle'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Chip from '@mui/material/Chip'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink, useLocation } from 'react-router'
import type { ExperienceLevel, WorkerOffer, WorkerProfileDetail, WorkerStatus } from '../../api/types'
import { EmptyState } from '../../components/EmptyState'
import { PageHeader } from '../../components/PageHeader'
import { PageLoader } from '../../components/PageLoader'
import { useAuth } from '../../features/auth/authContext'
import { useServices } from '../../features/booking/hooks'
import { useWorkerOffers, useWorkerProfile } from '../../features/worker/hooks'
import { OfferCard } from '../../features/worker/OfferCard'
import { DAY_NAMES } from '../../features/worker/profileSchema'
import { FEATURES } from '../../config/features'
import { useNow } from '../../lib/useNow'

/** Only statuses that need the worker's attention show an alert; active accounts show none. */
const STATUS_ALERT: Partial<Record<WorkerStatus, { severity: 'info' | 'error'; title: string; text: string }>> = {
  // Only reachable when worker verification is switched on (taskbridge.workers.require-verification).
  PENDING_VERIFICATION: {
    severity: 'info',
    title: 'Your account is awaiting verification',
    text: 'Our team reviews every new professional. You will start receiving job offers once your account is verified.',
  },
  SUSPENDED: {
    severity: 'error',
    title: 'Your account is suspended',
    text: 'You will not receive new job offers. Please contact support.',
  },
}

export function WorkerDashboardPage() {
  const { user } = useAuth()
  const location = useLocation()
  const profileSaved = (location.state as { profileSaved?: boolean } | null)?.profileSaved === true
  const profile = useWorkerProfile()
  const complete = profile.data?.complete === true

  if (profile.isPending) return <PageLoader />
  if (profile.isError) return <Alert severity="error">Could not load your profile: {profile.error.message}</Alert>

  const alert = STATUS_ALERT[profile.data.status]

  return (
    <>
      <PageHeader
        title={FEATURES.jobOffers ? "My jobs" : "My services"}
        subtitle={`Welcome, ${user?.fullName}.`}
        action={
          complete && (
            <Button component={RouterLink} to="/worker/profile" startIcon={<EditOutlined />}>
              Edit profile
            </Button>
          )
        }
      />
      <Stack spacing={3}>
        {profileSaved && (
          <Alert severity="success">
            {FEATURES.jobOffers
              ? 'Your profile is saved. Matching jobs will be offered to you here.'
              : 'Your profile is saved. Customers can now find you for these services.'}
          </Alert>
        )}
        {alert && (
          <Alert severity={alert.severity}>
            <AlertTitle>{alert.title}</AlertTitle>
            {alert.text}
          </Alert>
        )}
        {complete ? (
          <>
            <ProfileSummary profile={profile.data} />
            {FEATURES.jobOffers && <OffersList />}
          </>
        ) : (
          <SetupPrompt />
        )}
      </Stack>
    </>
  )
}

function SetupPrompt() {
  return (
    <Card>
      <CardContent sx={{ p: { xs: 3, sm: 4 } }}>
        <Typography variant="h6" component="h2" gutterBottom>
          {FEATURES.jobOffers ? 'Set up your profile to start receiving jobs' : 'Set up your professional profile'}
        </Typography>
        <Typography color="text.secondary" sx={{ mb: 2 }}>
          {FEATURES.jobOffers
            ? 'We match each job to the most suitable available professional. Tell us:'
            : 'Tell us which services you offer, and where and when you work:'}
        </Typography>
        <Stack spacing={1} sx={{ mb: 3 }}>
          {['Which services you offer, and your experience', 'Where you are based and how far you travel', 'Which days and hours you work'].map(
            (item) => (
              <Stack key={item} direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                <TaskAltOutlined color="primary" fontSize="small" />
                <Typography>{item}</Typography>
              </Stack>
            ),
          )}
        </Stack>
        <Button component={RouterLink} to="/worker/profile" variant="contained" size="large">
          Set up profile
        </Button>
      </CardContent>
    </Card>
  )
}

function ProfileSummary({ profile }: { profile: WorkerProfileDetail }) {
  const services = useServices()
  const names = new Map(services.data?.map((s) => [s.code, s.name]))
  const days = profile.workingHours.map((h) => DAY_NAMES[h.dayOfWeek - 1]!.slice(0, 3)).join(', ')

  return (
    <Card>
      <CardContent>
        <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap', mb: 1.5 }}>
          {profile.skills.map((s) => (
            <Chip
              key={s.serviceCode}
              label={`${names.get(s.serviceCode) ?? s.serviceCode} · ${LEVEL_LABEL[s.experienceLevel]}`}
              size="small"
              color="primary"
              variant="outlined"
            />
          ))}
        </Stack>
        <Typography variant="body2" color="text.secondary">
          Within {profile.maxTravelKm} km of {profile.baseAddress?.city} · up to {profile.maxDailyJobs} job
          {profile.maxDailyJobs === 1 ? '' : 's'} a day · {days}
        </Typography>
      </CardContent>
    </Card>
  )
}

const LEVEL_LABEL: Record<ExperienceLevel, string> = { JUNIOR: 'Junior', SKILLED: 'Skilled', EXPERT: 'Expert' }

const ACTIVE_JOB_STATUSES = ['CONFIRMED', 'IN_PROGRESS']

function OffersList() {
  const offers = useWorkerOffers(true)
  const hasOpenOffer = offers.data?.some((o) => o.status === 'OFFERED') ?? false
  const now = useNow(hasOpenOffer)

  if (offers.isPending) return <Skeleton variant="rounded" height={160} />
  if (offers.isError) return <Alert severity="error">Your offers could not be loaded: {offers.error.message}</Alert>
  if (offers.data.length === 0) {
    return (
      <EmptyState
        icon={WorkOutlineOutlined}
        title="No job offers yet"
        text="When a customer books a job that matches your skills, area and hours, it is offered to you here."
      />
    )
  }

  const newOffers = offers.data.filter((o) => o.status === 'OFFERED')
  const activeJobs = offers.data
    .filter((o) => o.status === 'ACCEPTED' && ACTIVE_JOB_STATUSES.includes(o.job.status))
    .sort((a, b) => `${a.job.date}${a.job.windowStart}`.localeCompare(`${b.job.date}${b.job.windowStart}`))
  const history = offers.data.filter((o) => !newOffers.includes(o) && !activeJobs.includes(o))

  return (
    <Stack spacing={4}>
      <OfferSection title="New offers" empty="No new offers right now." offers={newOffers} now={now} />
      <OfferSection title="Your upcoming jobs" empty="Jobs you accept appear here." offers={activeJobs} now={now} />
      {history.length > 0 && <OfferSection title="History" offers={history} now={now} />}
    </Stack>
  )
}

function OfferSection({ title, empty, offers, now }: { title: string; empty?: string; offers: WorkerOffer[]; now: number }) {
  const id = `section-${title.toLowerCase().replace(/\s+/g, '-')}`
  return (
    <Stack spacing={2} component="section" aria-labelledby={id}>
      <Typography id={id} variant="h6" component="h2">
        {title} {offers.length > 0 && <Chip size="small" label={offers.length} sx={{ ml: 1 }} />}
      </Typography>
      {offers.length === 0 ? (
        <Typography color="text.secondary">{empty}</Typography>
      ) : (
        offers.map((offer) => <OfferCard key={offer.id} offer={offer} now={now} />)
      )}
    </Stack>
  )
}
