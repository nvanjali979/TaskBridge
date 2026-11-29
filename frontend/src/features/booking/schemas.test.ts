import { describe, expect, it } from 'vitest'
import { bookingSchema, normalisePostcode, stepForServerField } from './schemas'

const valid = {
  description: 'The kitchen tap is leaking.',
  urgency: 'STANDARD' as const,
  date: '2026-12-10',
  windowStart: '10:00:00',
  postcode: '1012 RJ',
  houseNumber: '147',
  addition: '',
}

describe('bookingSchema', () => {
  it('accepts a complete booking', () => {
    expect(bookingSchema.safeParse(valid).success).toBe(true)
  })

  it.each([
    ['description', 'Leak'],
    ['date', ''],
    ['windowStart', ''],
    ['postcode', '123AB'],
    ['postcode', '0123 AB'],
    ['houseNumber', '0'],
    ['houseNumber', 'twelve'],
  ])('rejects invalid %s %j', (field, value) => {
    const result = bookingSchema.safeParse({ ...valid, [field]: value })
    expect(result.success).toBe(false)
    expect(result.error?.issues[0]?.path).toEqual([field])
  })

  it('accepts postcodes with or without a space, in any case', () => {
    expect(bookingSchema.safeParse({ ...valid, postcode: '1012rj' }).success).toBe(true)
  })
})

describe('helpers', () => {
  it('normalises postcodes', () => {
    expect(normalisePostcode(' 1012 rj ')).toBe('1012RJ')
  })

  it('maps server field errors to wizard steps', () => {
    expect(stepForServerField('description')).toBe(0)
    expect(stepForServerField('windowStart')).toBe(1)
    expect(stepForServerField('date')).toBe(1)
    expect(stepForServerField('houseNumber')).toBe(2)
    expect(stepForServerField('address.postcode')).toBe(2)
    expect(stepForServerField('unknown')).toBe(0)
  })
})
