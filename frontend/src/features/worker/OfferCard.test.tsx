import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { WorkerOffer } from '../../api/types'
import { OfferCard } from './OfferCard'

const NOW = Date.parse('2026-12-01T09:00:00Z')

function offer(overrides: Partial<WorkerOffer> = {}, job: Partial<WorkerOffer['job']> = {}): WorkerOffer {
  return {
    id: 'offer-1',
    status: 'OFFERED',
    offeredAt: '2026-12-01T08:50:00Z',
    expiresAt: '2026-12-01T09:05:00Z',
    distanceKm: 1.5,
    score: { skill: 100, availability: 100, distance: 85, rating: 80, workload: 100, total: 94.97 },
    ...overrides,
    job: {
      bookingId: 'booking-1',
      reference: 'TB-100001',
      serviceCode: 'PLUMBING',
      serviceName: 'Plumbing',
      description: 'The kitchen tap is leaking.',
      urgency: 'STANDARD',
      status: 'OFFERED',
      date: '2026-12-03',
      windowStart: '10:00:00',
      windowEnd: '12:00:00',
      estimatedDurationMinutes: 90,
      area: '1012 Amsterdam',
      jobValueNet: 127.5,
      address: null,
      customerName: null,
      customerPhone: null,
      ...job,
    },
  }
}

function renderCard(o: WorkerOffer) {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <OfferCard offer={o} now={NOW} />
    </QueryClientProvider>,
  )
}

afterEach(() => vi.restoreAllMocks())

describe('OfferCard', () => {
  it('shows an open offer with countdown, area only and accept/decline', () => {
    renderCard(offer())

    expect(screen.getByText('Respond within 5:00')).toBeInTheDocument()
    expect(screen.getByText('1012 Amsterdam')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Accept job' })).toBeEnabled()
    expect(screen.getByRole('button', { name: 'Decline' })).toBeEnabled()
  })

  it('accepts the offer', async () => {
    const fetchMock = vi
      .spyOn(globalThis, 'fetch')
      .mockResolvedValue(new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } }))
    renderCard(offer())

    await userEvent.click(screen.getByRole('button', { name: 'Accept job' }))

    expect(fetchMock.mock.calls[0]![0]).toBe('/api/worker/offers/offer-1/accept')
  })

  it('asks for confirmation before declining', async () => {
    const fetchMock = vi
      .spyOn(globalThis, 'fetch')
      .mockResolvedValue(new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } }))
    renderCard(offer())

    await userEvent.click(screen.getByRole('button', { name: 'Decline' }))
    expect(fetchMock).not.toHaveBeenCalled()
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Decline' }))

    expect(fetchMock.mock.calls[0]![0]).toBe('/api/worker/offers/offer-1/decline')
  })

  it('hides the buttons once the response time has passed', () => {
    renderCard(offer({ expiresAt: '2026-12-01T08:59:00Z' }))

    expect(screen.getByText('Response time has passed')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Accept job' })).not.toBeInTheDocument()
  })

  it('shows the address, customer and next step for an accepted job', () => {
    renderCard(
      offer(
        { status: 'ACCEPTED' },
        {
          status: 'CONFIRMED',
          address: 'Nieuwezijds Voorburgwal 147, 1012 RJ Amsterdam',
          customerName: 'Anna de Vries',
          customerPhone: '+31 6 11112222',
        },
      ),
    )

    expect(screen.getByText('Confirmed')).toBeInTheDocument()
    expect(screen.getByText('Nieuwezijds Voorburgwal 147, 1012 RJ Amsterdam')).toBeInTheDocument()
    expect(screen.getByText('Anna de Vries')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '+31 6 11112222' })).toHaveAttribute('href', 'tel:+31611112222')
    expect(screen.getByRole('button', { name: 'Start job' })).toBeInTheDocument()
  })

  it('offers to complete a job in progress', () => {
    renderCard(offer({ status: 'ACCEPTED' }, { status: 'IN_PROGRESS' }))
    expect(screen.getByRole('button', { name: 'Mark as completed' })).toBeInTheDocument()
  })
})
