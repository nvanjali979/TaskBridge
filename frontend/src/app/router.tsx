import { createBrowserRouter } from 'react-router'
import { AppLayout } from '../components/AppLayout'
import { LoginPage } from '../features/auth/LoginPage'
import { RegisterPage } from '../features/auth/RegisterPage'
import { RequireRole } from '../features/auth/RequireRole'
import { AdminDashboardPage } from '../pages/admin/AdminDashboardPage'
import { CustomerDashboardPage } from '../pages/customer/CustomerDashboardPage'
import { HomePage } from '../pages/HomePage'
import { NotFoundPage } from '../pages/NotFoundPage'
import { WorkerDashboardPage } from '../pages/worker/WorkerDashboardPage'

export const router = createBrowserRouter([
  {
    element: <AppLayout />,
    children: [
      { index: true, element: <HomePage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'register', element: <RegisterPage /> },
      {
        path: 'customer',
        element: <RequireRole roles={['CUSTOMER']} />,
        children: [{ index: true, element: <CustomerDashboardPage /> }],
      },
      {
        path: 'worker',
        element: <RequireRole roles={['WORKER']} />,
        children: [{ index: true, element: <WorkerDashboardPage /> }],
      },
      {
        path: 'admin',
        element: <RequireRole roles={['ADMIN']} />,
        children: [{ index: true, element: <AdminDashboardPage /> }],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])
