import { createContext, useContext } from 'react'
import type { Role, User } from '../../api/types'
import type { RegisterInput } from './authApi'

export type AuthStatus = 'loading' | 'authenticated' | 'anonymous'
export type AccountType = 'customer' | 'worker'

export interface AuthContextValue {
  user: User | null
  status: AuthStatus
  login: (email: string, password: string) => Promise<User>
  register: (type: AccountType, input: RegisterInput) => Promise<User>
  logout: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>')
  return value
}

/** Where each role lands after signing in. */
export function homePathFor(role: Role): string {
  switch (role) {
    case 'CUSTOMER':
      return '/customer'
    case 'WORKER':
      return '/worker'
    case 'ADMIN':
      return '/admin'
  }
}
