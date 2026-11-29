import AssignmentTurnedInOutlined from '@mui/icons-material/AssignmentTurnedInOutlined'
import EditNoteOutlined from '@mui/icons-material/EditNoteOutlined'
import HowToRegOutlined from '@mui/icons-material/HowToRegOutlined'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { homePathFor, useAuth } from '../features/auth/authContext'
import { SERVICES } from '../lib/services'

const STEPS = [
  { icon: EditNoteOutlined, title: 'Describe the job', text: 'Pick a service, tell us what needs doing, and choose a date, time and address.' },
  { icon: HowToRegOutlined, title: 'We match a professional', text: 'We find the best available pro by skills, distance, rating and workload.' },
  { icon: AssignmentTurnedInOutlined, title: 'Get it done', text: 'Your pro confirms, you track the booking, then rate the job when it is finished.' },
]

const responsiveGrid = {
  display: 'grid',
  gap: 2,
  gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, 1fr)', md: 'repeat(3, 1fr)' },
}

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
            <Button component={RouterLink} to={homePathFor(user.role)} variant="contained" color="secondary" size="large">
              Go to my dashboard
            </Button>
          ) : (
            <>
              <Button component={RouterLink} to="/register" variant="contained" color="secondary" size="large">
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
          Vetted professionals for repairs, maintenance and help around the home.
        </Typography>
        <Box sx={responsiveGrid}>
          {SERVICES.map(({ code, name, description, icon: Icon }) => (
            <Card key={code} sx={{ height: '100%' }}>
              <CardContent sx={{ display: 'flex', gap: 2, alignItems: 'flex-start' }}>
                <Box
                  sx={{
                    flexShrink: 0,
                    width: 48,
                    height: 48,
                    borderRadius: 2,
                    display: 'grid',
                    placeItems: 'center',
                    bgcolor: 'rgba(11,110,79,0.08)',
                    color: 'primary.main',
                  }}
                >
                  <Icon />
                </Box>
                <Box>
                  <Typography variant="subtitle1" component="h3" sx={{ fontWeight: 600 }}>
                    {name}
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    {description}
                  </Typography>
                </Box>
              </CardContent>
            </Card>
          ))}
        </Box>
      </Box>

      <Box component="section" aria-labelledby="how-heading">
        <Typography id="how-heading" variant="h4" component="h2" sx={{ mb: 3 }}>
          How it works
        </Typography>
        <Box sx={responsiveGrid}>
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
