import WorkOutlineOutlined from '@mui/icons-material/WorkOutlineOutlined'
import Alert from '@mui/material/Alert'
import AlertTitle from '@mui/material/AlertTitle'
import Stack from '@mui/material/Stack'
import { useQuery } from '@tanstack/react-query'
import { apiFetch } from '../../api/client'
import type { WorkerProfile, WorkerStatus } from '../../api/types'
import { EmptyState } from '../../components/EmptyState'
import { PageHeader } from '../../components/PageHeader'
import { PageLoader } from '../../components/PageLoader'
import { useAuth } from '../../features/auth/authContext'

const STATUS_ALERT: Record<WorkerStatus, { severity: 'info' | 'success' | 'error'; title: string; text: string }> = {
  PENDING_VERIFICATION: {
    severity: 'info',
    title: 'Your account is awaiting verification',
    text: 'Our team reviews every new professional. You will start receiving job offers once your account is verified.',
  },
  ACTIVE: {
    severity: 'success',
    title: 'Your account is verified',
    text: 'You can receive job offers that match your skills, service area and working hours.',
  },
  SUSPENDED: {
    severity: 'error',
    title: 'Your account is suspended',
    text: 'You will not receive new job offers. Please contact support.',
  },
}

export function WorkerDashboardPage() {
  const { user } = useAuth()
  const profile = useQuery({
    queryKey: ['worker', 'profile'],
    queryFn: () => apiFetch<WorkerProfile>('/worker/profile'),
  })

  const alert = profile.data ? STATUS_ALERT[profile.data.status] : null

  return (
    <>
      <PageHeader title="My jobs" subtitle={`Welcome, ${user?.fullName}.`} />
      {profile.isPending ? (
        <PageLoader />
      ) : (
        <Stack spacing={3}>
          {profile.isError && <Alert severity="error">Could not load your profile: {profile.error.message}</Alert>}
          {alert && (
            <Alert severity={alert.severity}>
              <AlertTitle>{alert.title}</AlertTitle>
              {alert.text}
            </Alert>
          )}
          <EmptyState
            icon={WorkOutlineOutlined}
            title="No job offers yet"
            text="Job offers matched to your skills and availability will appear here, with a time limit to accept or decline."
          />
        </Stack>
      )}
    </>
  )
}
