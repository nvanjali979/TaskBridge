import CategoryOutlined from '@mui/icons-material/CategoryOutlined'
import EventNoteOutlined from '@mui/icons-material/EventNoteOutlined'
import PeopleAltOutlined from '@mui/icons-material/PeopleAltOutlined'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Typography from '@mui/material/Typography'
import { PageHeader } from '../../components/PageHeader'

const SECTIONS = [
  { icon: PeopleAltOutlined, title: 'Workers', text: 'Verify new professionals and suspend accounts.' },
  { icon: EventNoteOutlined, title: 'Bookings', text: 'Monitor live bookings and handle unassigned jobs.' },
  { icon: CategoryOutlined, title: 'Services', text: 'Manage service categories, prices and durations.' },
]

export function AdminDashboardPage() {
  return (
    <>
      <PageHeader title="Admin" subtitle="Platform overview and management." />
      <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', md: 'repeat(3, 1fr)' } }}>
        {SECTIONS.map(({ icon: Icon, title, text }) => (
          <Card key={title}>
            <CardContent>
              <Icon color="primary" sx={{ mb: 1 }} />
              <Typography variant="h6" component="h2">
                {title}
              </Typography>
              <Typography color="text.secondary">{text}</Typography>
            </CardContent>
          </Card>
        ))}
      </Box>
    </>
  )
}
