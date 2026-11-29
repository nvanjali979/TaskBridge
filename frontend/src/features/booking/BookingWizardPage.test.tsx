import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi, type MockInstance } from 'vitest'
import { addDays, todayInAmsterdam } from '../../lib/dates'
import { BookingWizardPage } from './BookingWizardPage'

const SERVICE = {
  code: 'PLUMBING',
  name: 'Plumbing',
  description: 'Leaks and taps',
  defaultDurationMinutes: 90,
  fromPrice: 131,
  requiredCertification: null,
}
const WINDOWS = ['08', '10', '12', '14', '16', '18'].map((h) => ({
  start: `${h}:00:00`,
  end: `${String(Number(h) + 2).padStart(2, '0')}:00:00`,
  outOfHours: h === '18',
}))
const ESTIMATE = {
  calloutFee: 45,
  labour: 82.5,
  surcharges: [],
  net: 127.5,
  vatRate: 0.21,
  vat: 26.78,
  total: 154.28,
  low: 131,
  high: 178,
  durationMinutes: 90,
}
const ADDRESS = {
  postcode: '1012RJ',
  houseNumber: 147,
  addition: null,
  street: 'Nieuwezijds Voorburgwal',
  city: 'Amsterdam',
  latitude: 52.37,
  longitude: 4.89,
}

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

let fetchMock: MockInstance<typeof fetch>

beforeEach(() => {
  fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url = String(input)
    if (url === '/api/services/PLUMBING') return json(SERVICE)
    if (url === '/api/arrival-windows') return json(WINDOWS)
    if (url === '/api/pricing/estimate') return json(ESTIMATE)
    if (url.startsWith('/api/addresses/lookup')) {
      return url.includes('postcode=1012RJ') && url.includes('houseNumber=147')
        ? json(ADDRESS)
        : json({ title: 'Validation failed', errors: { houseNumber: 'We could not find this address.' } }, 400)
    }
    if (url === '/api/bookings' && init?.method === 'POST') return json({ id: 'b-1' }, 201)
    return json({ title: 'Not found' }, 404)
  })
})

afterEach(() => vi.restoreAllMocks())

function renderWizard() {
  const router = createMemoryRouter(
    [
      { path: '/customer/book/:serviceCode', element: <BookingWizardPage /> },
      { path: '/customer/bookings/:id', element: <p>Booking page</p> },
    ],
    { initialEntries: ['/customer/book/PLUMBING'] },
  )
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
}

describe('BookingWizardPage', () => {
  it('walks through all steps and submits one booking with an idempotency key', async () => {
    const user = userEvent.setup()
    renderWizard()

    // Step 1: details
    await user.type(await screen.findByLabelText(/What do you need help with/), 'The kitchen tap is leaking badly.')
    expect(await screen.findByText('€131 – €178')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Continue' }))

    // Step 2: date and window
    const date = addDays(todayInAmsterdam(), 3)
    fireEvent.change(screen.getByLabelText('Date'), { target: { value: date } })
    await user.click(screen.getByRole('radio', { name: /10:00–12:00/ }))
    await user.click(screen.getByRole('button', { name: 'Continue' }))

    // Step 3: address, verified by lookup
    await user.type(screen.getByLabelText('Postcode'), '1012 rj')
    await user.type(screen.getByLabelText('House number'), '147')
    expect(await screen.findByText('Nieuwezijds Voorburgwal 147, 1012 RJ Amsterdam', {}, { timeout: 3000 })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Continue' }))

    // Step 4: review and submit
    expect(screen.getByText('The kitchen tap is leaking badly.')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Request booking' }))

    expect(await screen.findByText('Booking page')).toBeInTheDocument()
    const createCall = fetchMock.mock.calls.find(([url, init]) => url === '/api/bookings' && init?.method === 'POST')!
    const headers = createCall[1]!.headers as Record<string, string>
    expect(headers['Idempotency-Key']).toMatch(/^[0-9a-f-]{36}$/)
    expect(JSON.parse(createCall[1]!.body as string)).toEqual({
      serviceCode: 'PLUMBING',
      description: 'The kitchen tap is leaking badly.',
      urgency: 'STANDARD',
      date,
      windowStart: '10:00:00',
      address: { postcode: '1012RJ', houseNumber: 147 },
    })
  })

  it('does not continue past details with a too-short description', async () => {
    const user = userEvent.setup()
    renderWizard()

    await user.type(await screen.findByLabelText(/What do you need help with/), 'Leak')
    await user.click(screen.getByRole('button', { name: 'Continue' }))

    expect(await screen.findByText('Describe the job in at least 10 characters')).toBeInTheDocument()
    expect(screen.queryByLabelText('Date')).not.toBeInTheDocument()
  })

  it('shows an error for an address that does not exist and blocks continuing', async () => {
    const user = userEvent.setup()
    renderWizard()

    await user.type(await screen.findByLabelText(/What do you need help with/), 'The kitchen tap is leaking badly.')
    await user.click(screen.getByRole('button', { name: 'Continue' }))
    fireEvent.change(screen.getByLabelText('Date'), { target: { value: addDays(todayInAmsterdam(), 3) } })
    await user.click(screen.getByRole('radio', { name: /10:00–12:00/ }))
    await user.click(screen.getByRole('button', { name: 'Continue' }))

    await user.type(screen.getByLabelText('Postcode'), '9999 ZZ')
    await user.type(screen.getByLabelText('House number'), '1')

    expect(await screen.findByText('We could not find this address.', {}, { timeout: 3000 })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled()
  })
})
