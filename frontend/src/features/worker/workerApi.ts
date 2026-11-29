import { apiFetch } from '../../api/client'
import type { UpdateWorkerProfileRequest, WorkerOffer, WorkerProfileDetail } from '../../api/types'

export const workerApi = {
  profile: () => apiFetch<WorkerProfileDetail>('/worker/profile'),
  saveProfile: (request: UpdateWorkerProfileRequest) =>
    apiFetch<WorkerProfileDetail>('/worker/profile', { method: 'PUT', body: request }),
  offers: () => apiFetch<WorkerOffer[]>('/worker/offers'),
}
