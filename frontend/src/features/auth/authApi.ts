import { apiFetch } from '../../api/client'
import type { AuthResponse, User } from '../../api/types'

export interface RegisterInput {
  email: string
  password: string
  fullName: string
  phone?: string
}

export const authApi = {
  login: (email: string, password: string) =>
    apiFetch<AuthResponse>('/auth/login', { method: 'POST', body: { email, password }, auth: false }),

  registerCustomer: (input: RegisterInput) =>
    apiFetch<AuthResponse>('/auth/register/customer', { method: 'POST', body: input, auth: false }),

  registerWorker: (input: RegisterInput) =>
    apiFetch<AuthResponse>('/auth/register/worker', { method: 'POST', body: input, auth: false }),

  me: () => apiFetch<User>('/auth/me'),
}
