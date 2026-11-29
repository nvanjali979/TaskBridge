import { describe, expect, it } from 'vitest'
import { loginSchema, registerSchema } from './schemas'

const validCustomer = {
  accountType: 'customer' as const,
  fullName: 'Anna de Vries',
  email: 'anna@example.nl',
  password: 'Password123',
  phone: '',
}

describe('registerSchema', () => {
  it('accepts a customer without a phone number', () => {
    expect(registerSchema.safeParse(validCustomer).success).toBe(true)
  })

  it('requires a phone number for workers', () => {
    const result = registerSchema.safeParse({ ...validCustomer, accountType: 'worker' })
    expect(result.success).toBe(false)
    expect(result.error?.issues[0]?.path).toEqual(['phone'])
  })

  it('accepts a Dutch mobile number for workers', () => {
    const result = registerSchema.safeParse({ ...validCustomer, accountType: 'worker', phone: '+31 6 12345678' })
    expect(result.success).toBe(true)
  })

  it('rejects malformed phone numbers', () => {
    expect(registerSchema.safeParse({ ...validCustomer, phone: 'call me' }).success).toBe(false)
  })

  it('rejects short passwords', () => {
    expect(registerSchema.safeParse({ ...validCustomer, password: 'short' }).success).toBe(false)
  })
})

describe('loginSchema', () => {
  it('trims the email address', () => {
    const result = loginSchema.parse({ email: '  anna@example.nl ', password: 'x' })
    expect(result.email).toBe('anna@example.nl')
  })

  it('rejects an invalid email address', () => {
    expect(loginSchema.safeParse({ email: 'anna', password: 'x' }).success).toBe(false)
  })
})
