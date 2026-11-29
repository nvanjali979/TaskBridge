import { apiFetch } from '../../api/client'
import type {
  ArrivalWindowOption,
  Booking,
  CreateBookingRequest,
  GeocodedAddress,
  PriceEstimate,
  Service,
  Urgency,
} from '../../api/types'

export interface EstimateInput {
  serviceCode: string
  urgency: Urgency
  date?: string
  windowStart?: string
}

export const bookingApi = {
  services: () => apiFetch<Service[]>('/services', { auth: false }),
  service: (code: string) => apiFetch<Service>(`/services/${encodeURIComponent(code)}`, { auth: false }),
  arrivalWindows: () => apiFetch<ArrivalWindowOption[]>('/arrival-windows', { auth: false }),
  estimate: (input: EstimateInput) =>
    apiFetch<PriceEstimate>('/pricing/estimate', { method: 'POST', body: input, auth: false }),

  lookupAddress: (postcode: string, houseNumber: number, addition?: string) => {
    const params = new URLSearchParams({ postcode, houseNumber: String(houseNumber) })
    if (addition) params.set('addition', addition)
    return apiFetch<GeocodedAddress>(`/addresses/lookup?${params}`)
  },

  create: (idempotencyKey: string, request: CreateBookingRequest) =>
    apiFetch<Booking>('/bookings', {
      method: 'POST',
      body: request,
      headers: { 'Idempotency-Key': idempotencyKey },
    }),
  list: () => apiFetch<Booking[]>('/bookings'),
  get: (id: string) => apiFetch<Booking>(`/bookings/${encodeURIComponent(id)}`),
  cancel: (id: string, reason?: string) =>
    apiFetch<Booking>(`/bookings/${encodeURIComponent(id)}/cancel`, { method: 'POST', body: { reason } }),
}
