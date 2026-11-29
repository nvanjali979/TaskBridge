import { describe, expect, it } from 'vitest'
import {
  formatAddress,
  formatDate,
  formatDuration,
  formatEuro,
  formatPostcode,
  formatPriceRange,
  formatTime,
} from './format'

describe('format', () => {
  it('formats euros', () => {
    expect(formatEuro(154.28)).toBe('€154.28')
    expect(formatPriceRange(131, 178)).toBe('€131 – €178')
  })

  it('formats a Dutch local date without shifting the day', () => {
    expect(formatDate('2026-12-01')).toContain('1 Dec 2026')
    expect(formatDate('2026-12-01')).toContain('Tue')
  })

  it('formats times and durations', () => {
    expect(formatTime('10:00:00')).toBe('10:00')
    expect(formatDuration(90)).toBe('1 h 30 min')
    expect(formatDuration(180)).toBe('3 h')
    expect(formatDuration(45)).toBe('45 min')
  })

  it('formats Dutch postcodes and addresses', () => {
    expect(formatPostcode('1012RJ')).toBe('1012 RJ')
    expect(
      formatAddress({ postcode: '3511AB', houseNumber: 12, addition: 'A', street: 'Oudegracht', city: 'Utrecht' }),
    ).toBe('Oudegracht 12-A, 3511 AB Utrecht')
  })
})
