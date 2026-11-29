import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import type { SvgIconComponent } from '@mui/icons-material'
import type { ReactNode } from 'react'

export function EmptyState({
  icon: Icon,
  title,
  text,
  action,
}: {
  icon: SvgIconComponent
  title: string
  text: string
  action?: ReactNode
}) {
  return (
    <Card>
      <CardContent>
        <Stack spacing={1.5} sx={{ alignItems: 'center', textAlign: 'center', py: 6 }}>
          <Icon color="disabled" sx={{ fontSize: 48 }} />
          <Typography variant="h6" component="h2">
            {title}
          </Typography>
          <Typography color="text.secondary" sx={{ maxWidth: 420 }}>
            {text}
          </Typography>
          {action}
        </Stack>
      </CardContent>
    </Card>
  )
}
