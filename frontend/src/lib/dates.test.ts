import { describe, expect, it } from 'vitest'
import { addDays, isWindowTooSoon, todayInAmsterdam } from './dates'

// 2026-12-01 09:30 in Amsterdam (CET, UTC+1)
const NOW = new Date('2026-12-01T08:30:00Z')

describe('dates', () => {
  it('uses the Dutch calendar date', () => {
    expect(todayInAmsterdam(NOW)).toBe('2026-12-01')
    // 23:30 UTC is already the next day in Amsterdam
    expect(todayInAmsterdam(new Date('2026-12-01T23:30:00Z'))).toBe('2026-12-02')
  })

  it('adds days across month boundaries', () => {
    expect(addDays('2026-12-30', 3)).toBe('2027-01-02')
  })

  it('requires 12 hours notice for standard jobs', () => {
    expect(isWindowTooSoon('2026-12-01', '18:00:00', 'STANDARD', NOW)).toBe(true) // 8.5 h ahead
    expect(isWindowTooSoon('2026-12-02', '08:00:00', 'STANDARD', NOW)).toBe(false) // 22.5 h ahead
  })

  it('allows urgent jobs from 1 hour ahead', () => {
    expect(isWindowTooSoon('2026-12-01', '10:00:00', 'URGENT', NOW)).toBe(true) // 30 min ahead
    expect(isWindowTooSoon('2026-12-01', '12:00:00', 'URGENT', NOW)).toBe(false)
  })
})
