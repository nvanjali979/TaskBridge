import ArrowForwardRounded from '@mui/icons-material/ArrowForwardRounded'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import CardActionArea from '@mui/material/CardActionArea'
import CardContent from '@mui/material/CardContent'
import Skeleton from '@mui/material/Skeleton'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { useServices } from '../features/booking/hooks'
import { formatEuroWhole } from '../lib/format'
import { ServiceIcon } from '../lib/services'

const grid = {
  display: 'grid',
  gap: 2,
  gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, 1fr)', md: 'repeat(3, 1fr)' },
}

/** Clickable service cards that start the booking flow. */
export function ServiceGrid() {
  const services = useServices()

  if (services.isPending) {
    return (
      <Box sx={grid}>
        {Array.from({ length: 9 }, (_, i) => (
          <Skeleton key={i} variant="rounded" height={112} />
        ))}
      </Box>
    )
  }
  if (services.isError) {
    return <Alert severity="error">Services could not be loaded: {services.error.message}</Alert>
  }

  return (
    <Box sx={grid}>
      {services.data.map((service) => {
        return (
          <Card key={service.code} sx={{ height: '100%' }}>
            <CardActionArea
              component={RouterLink}
              to={`/customer/book/${service.code}`}
              sx={{ height: '100%', '&:hover .service-arrow': { transform: 'translateX(4px)' } }}
            >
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
                  <ServiceIcon code={service.code} />
                </Box>
                <Box sx={{ flexGrow: 1 }}>
                  <Typography variant="subtitle1" component="h3" sx={{ fontWeight: 600 }}>
                    {service.name}
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    {service.description}
                  </Typography>
                  <Typography variant="body2" sx={{ mt: 1, fontWeight: 600, color: 'primary.main' }}>
                    From {formatEuroWhole(service.fromPrice)}
                  </Typography>
                </Box>
                <ArrowForwardRounded
                  className="service-arrow"
                  fontSize="small"
                  color="action"
                  sx={{ alignSelf: 'center', transition: 'transform 150ms' }}
                />
              </CardContent>
            </CardActionArea>
          </Card>
        )
      })}
    </Box>
  )
}
