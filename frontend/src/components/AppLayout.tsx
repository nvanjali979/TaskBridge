import HandymanOutlined from '@mui/icons-material/HandymanOutlined'
import AppBar from '@mui/material/AppBar'
import Avatar from '@mui/material/Avatar'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Container from '@mui/material/Container'
import Divider from '@mui/material/Divider'
import IconButton from '@mui/material/IconButton'
import Menu from '@mui/material/Menu'
import MenuItem from '@mui/material/MenuItem'
import Toolbar from '@mui/material/Toolbar'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { Outlet, Link as RouterLink, useNavigate } from 'react-router'
import type { Role } from '../api/types'
import { FEATURES } from '../config/features'
import { homePathFor, useAuth } from '../features/auth/authContext'

const CURRENT_YEAR = new Date().getFullYear()

const DASHBOARD_LABEL: Record<Role, string> = {
  CUSTOMER: 'My bookings',
  WORKER: FEATURES.jobOffers ? 'My jobs' : 'My services',
  ADMIN: 'Admin',
}

export function AppLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [menuAnchor, setMenuAnchor] = useState<HTMLElement | null>(null)

  const handleLogout = () => {
    setMenuAnchor(null)
    logout()
    navigate('/', { replace: true })
  }

  return (
    <Box sx={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <AppBar position="sticky" color="inherit" elevation={0} sx={{ borderBottom: 1, borderColor: 'divider' }}>
        <Container maxWidth="lg">
          <Toolbar disableGutters sx={{ gap: 1 }}>
            <Box
              component={RouterLink}
              to="/"
              sx={{ display: 'flex', alignItems: 'center', gap: 1, color: 'primary.main', textDecoration: 'none' }}
            >
              <HandymanOutlined />
              <Typography variant="h6" sx={{ fontWeight: 800, letterSpacing: '-0.02em' }}>
                TaskBridge
              </Typography>
            </Box>
            <Box sx={{ flexGrow: 1 }} />
            {user ? (
              <>
                <Button component={RouterLink} to={homePathFor(user.role)}>
                  {DASHBOARD_LABEL[user.role]}
                </Button>
                <IconButton
                  onClick={(e) => setMenuAnchor(e.currentTarget)}
                  aria-label="Account menu"
                  aria-haspopup="menu"
                >
                  <Avatar sx={{ width: 34, height: 34, bgcolor: 'primary.main', fontSize: 15 }}>
                    {initials(user.fullName)}
                  </Avatar>
                </IconButton>
                <Menu anchorEl={menuAnchor} open={!!menuAnchor} onClose={() => setMenuAnchor(null)}>
                  <Box sx={{ px: 2, py: 1 }}>
                    <Typography sx={{ fontWeight: 600 }}>{user.fullName}</Typography>
                    <Typography variant="body2" color="text.secondary">
                      {user.email}
                    </Typography>
                  </Box>
                  <Divider />
                  <MenuItem onClick={handleLogout}>Log out</MenuItem>
                </Menu>
              </>
            ) : (
              <>
                <Button component={RouterLink} to="/login">
                  Log in
                </Button>
                <Button component={RouterLink} to="/register" variant="contained">
                  Sign up
                </Button>
              </>
            )}
          </Toolbar>
        </Container>
      </AppBar>

      <Container component="main" maxWidth="lg" sx={{ flexGrow: 1, py: 4 }}>
        <Outlet />
      </Container>

      <Box component="footer" sx={{ borderTop: 1, borderColor: 'divider', py: 3 }}>
        <Container maxWidth="lg">
          <Typography variant="body2" color="text.secondary">
            © {CURRENT_YEAR} TaskBridge · The right professional, for the right job, at the right time.
          </Typography>
        </Container>
      </Box>
    </Box>
  )
}

function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]!.toUpperCase())
    .join('')
}
