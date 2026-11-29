import { apiFetch } from '../../api/client'
import type { UpdateWorkerProfileRequest, WorkerOffer, WorkerProfileDetail } from '../../api/types'

export const workerApi = {
  profile: () => apiFetch<WorkerProfileDetail>('/worker/profile'),
  saveProfile: (request: UpdateWorkerProfileRequest) =>
    apiFetch<WorkerProfileDetail>('/worker/profile', { method: 'PUT', body: request }),
  offers: () => apiFetch<WorkerOffer[]>('/worker/offers'),
  accept: (offerId: string) =>
    apiFetch<WorkerOffer>(`/worker/offers/${encodeURIComponent(offerId)}/accept`, { method: 'POST' }),
  decline: (offerId: string) =>
    apiFetch<WorkerOffer>(`/worker/offers/${encodeURIComponent(offerId)}/decline`, { method: 'POST' }),
  startJob: (bookingId: string) =>
    apiFetch<void>(`/worker/jobs/${encodeURIComponent(bookingId)}/start`, { method: 'POST' }),
  completeJob: (bookingId: string) =>
    apiFetch<void>(`/worker/jobs/${encodeURIComponent(bookingId)}/complete`, { method: 'POST' }),
}
