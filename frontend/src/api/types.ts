export type Role = 'CUSTOMER' | 'WORKER' | 'ADMIN'

export interface User {
  id: string
  email: string
  fullName: string
  phone: string | null
  role: Role
}

export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresAt: string
  user: User
}

export type WorkerStatus = 'PENDING_VERIFICATION' | 'ACTIVE' | 'SUSPENDED'

export interface WorkerProfile {
  status: WorkerStatus
}
