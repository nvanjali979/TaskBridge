import { z } from 'zod'

const PHONE_PATTERN = /^\+?[0-9 ()-]{8,20}$/

export const loginSchema = z.object({
  email: z.string().trim().min(1, 'Enter your email address').pipe(z.email('Enter a valid email address')),
  password: z.string().min(1, 'Enter your password'),
})

export type LoginValues = z.infer<typeof loginSchema>

export const registerSchema = z
  .object({
    accountType: z.enum(['customer', 'worker']),
    fullName: z.string().trim().min(1, 'Enter your name').max(100, 'Use at most 100 characters'),
    email: z.string().trim().min(1, 'Enter your email address').pipe(z.email('Enter a valid email address')),
    password: z.string().min(8, 'Use at least 8 characters').max(72, 'Use at most 72 characters'),
    phone: z.string().trim(),
  })
  .superRefine((values, ctx) => {
    if (values.phone === '') {
      if (values.accountType === 'worker') {
        ctx.addIssue({ code: 'custom', path: ['phone'], message: 'Customers need a phone number to reach you' })
      }
      return
    }
    if (!PHONE_PATTERN.test(values.phone)) {
      ctx.addIssue({ code: 'custom', path: ['phone'], message: 'Enter a valid phone number, e.g. +31 6 12345678' })
    }
  })

export type RegisterValues = z.infer<typeof registerSchema>
