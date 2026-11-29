import { describe, expect, it } from 'vitest'
import { formatCountdown } from './useNow'

describe('formatCountdown', () => {
  it('shows minutes and seconds, and hours when needed', () => {
    expect(formatCountdown(754_000)).toBe('12:34')
    expect(formatCountdown(65_000)).toBe('1:05')
    expect(formatCountdown(3_754_000)).toBe('1:02:34')
  })

  it('never goes negative', () => {
    expect(formatCountdown(-5_000)).toBe('0:00')
  })
})
