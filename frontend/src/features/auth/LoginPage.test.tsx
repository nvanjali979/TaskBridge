import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from './AuthProvider'
import { LoginPage } from './LoginPage'

function renderLogin() {
  const router = createMemoryRouter(
    [
      { path: '/login', element: <LoginPage /> },
      { path: '/customer', element: <p>Customer dashboard</p> },
    ],
    { initialEntries: ['/login'] },
  )
  render(
    <QueryClientProvider client={new QueryClient()}>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
    </QueryClientProvider>,
  )
}

function jsonResponse(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

afterEach(() => vi.restoreAllMocks())

describe('LoginPage', () => {
  it('validates the form before calling the API', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch')
    renderLogin()

    await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByText('Enter your email address')).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('shows the server message for wrong credentials', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(jsonResponse(401, { detail: 'Invalid email or password.' }))
    renderLogin()

    await userEvent.type(screen.getByLabelText('Email'), 'anna@example.nl')
    await userEvent.type(screen.getByLabelText('Password'), 'wrong-password')
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByText('Invalid email or password.')).toBeInTheDocument()
  })

  it('signs in and redirects a customer to their dashboard', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      jsonResponse(200, {
        accessToken: 'token-123',
        tokenType: 'Bearer',
        expiresAt: '2030-01-01T00:00:00Z',
        user: { id: '1', email: 'anna@example.nl', fullName: 'Anna de Vries', phone: null, role: 'CUSTOMER' },
      }),
    )
    renderLogin()

    await userEvent.type(screen.getByLabelText('Email'), 'anna@example.nl')
    await userEvent.type(screen.getByLabelText('Password'), 'Password123')
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByText('Customer dashboard')).toBeInTheDocument()
    expect(localStorage.getItem('taskbridge.accessToken')).toBe('token-123')
  })
})
