import EventNoteOutlined from '@mui/icons-material/EventNoteOutlined'
import { EmptyState } from '../../components/EmptyState'
import { PageHeader } from '../../components/PageHeader'
import { useAuth } from '../../features/auth/authContext'

export function CustomerDashboardPage() {
  const { user } = useAuth()
  const firstName = user?.fullName.split(' ')[0]

  return (
    <>
      <PageHeader title="My bookings" subtitle={`Hi ${firstName}, here are your service requests.`} />
      <EmptyState
        icon={EventNoteOutlined}
        title="No bookings yet"
        text="When you book a service, you can follow its status here, from matching to completion."
      />
    </>
  )
}
