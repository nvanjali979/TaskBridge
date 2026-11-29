import AssignmentTurnedInOutlined from '@mui/icons-material/AssignmentTurnedInOutlined'
import EditNoteOutlined from '@mui/icons-material/EditNoteOutlined'
import HowToRegOutlined from '@mui/icons-material/HowToRegOutlined'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { ServiceGrid } from '../components/ServiceGrid'
import { homePathFor, useAuth } from '../features/auth/authContext'

const STEPS = [
  { icon: EditNoteOutlined, title: 'Describe the job', text: 'Pick a service, tell us what needs doing, and choose a date, time and address.' },
  { icon: HowToRegOutlined, title: 'We match a professional', text: 'We find the best available pro by skills, distance, rating and workload.' },
  { icon: AssignmentTurnedInOutlined, title: 'Get it done', text: 'Your pro confirms, you track the booking, then rate the job when it is finished.' },
]

export function HomePage() {
  const { user } = useAuth()

  return (
    <Stack spacing={8}>
      <Box
        component="section"
        sx={{
          borderRadius: 4,
          px: { xs: 3, md: 6 },
          py: { xs: 5, md: 8 },
          color: 'primary.contrastText',
          background: 'linear-gradient(135deg, #0b6e4f 0%, #128a64 60%, #1a9e74 100%)',
        }}
      >
        <Typography variant="h3" component="h1" sx={{ maxWidth: 640, fontSize: { xs: '2rem', md: '2.8rem' } }}>
          The right professional for every job around the house
        </Typography>
        <Typography sx={{ mt: 2, maxWidth: 560, opacity: 0.9, fontSize: '1.1rem' }}>
          Tell us what needs doing. TaskBridge matches you with a qualified, available professional nearby, so you
          don't have to compare dozens of profiles.
        </Typography>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mt: 4 }}>
          {user ? (
            <Button
              component={RouterLink}
              to={user.role === 'CUSTOMER' ? '/customer/book' : homePathFor(user.role)}
              variant="contained"
              color="secondary"
              size="large"
            >
              {user.role === 'CUSTOMER' ? 'Book a service' : 'Go to my dashboard'}
            </Button>
          ) : (
            <>
              <Button component={RouterLink} to="/customer/book" variant="contained" color="secondary" size="large">
                Book a service
              </Button>
              <Button
                component={RouterLink}
                to="/register?as=worker"
                variant="outlined"
                size="large"
                sx={{ color: 'inherit', borderColor: 'rgba(255,255,255,0.6)' }}
              >
                Become a professional
              </Button>
            </>
          )}
        </Stack>
      </Box>

      <Box component="section" aria-labelledby="services-heading">
        <Typography id="services-heading" variant="h4" component="h2" gutterBottom>
          Services
        </Typography>
        <Typography color="text.secondary" sx={{ mb: 3 }}>
          Vetted professionals for repairs, maintenance and help around the home. Prices include BTW.
        </Typography>
        <ServiceGrid />
      </Box>

      <Box component="section" aria-labelledby="how-heading">
        <Typography id="how-heading" variant="h4" component="h2" sx={{ mb: 3 }}>
          How it works
        </Typography>
        <Box sx={{ display: 'grid', gap: 3, gridTemplateColumns: { xs: '1fr', md: 'repeat(3, 1fr)' } }}>
          {STEPS.map(({ icon: Icon, title, text }, index) => (
            <Box key={title}>
              <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 1 }}>
                <Icon color="primary" />
                <Typography variant="h6" component="h3">
                  {index + 1}. {title}
                </Typography>
              </Stack>
              <Typography color="text.secondary">{text}</Typography>
            </Box>
          ))}
        </Box>
      </Box>
    </Stack>
  )
}
