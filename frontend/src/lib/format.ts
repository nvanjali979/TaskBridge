import type { Address } from '../api/types'

// English text with euro formatting (Ireland is an English-language eurozone locale).
const euro = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR' })
const euroWhole = new Intl.NumberFormat('en-IE', {
  style: 'currency',
  currency: 'EUR',
  minimumFractionDigits: 0,
  maximumFractionDigits: 0,
})

export const formatEuro = (amount: number) => euro.format(amount)

export const formatEuroWhole = (amount: number) => euroWhole.format(amount)

export const formatPriceRange = (low: number, high: number) => `${euroWhole.format(low)} – ${euroWhole.format(high)}`

/** "2026-12-01" → "Tue 1 Dec 2026". The input is already a Dutch local date, so no time-zone shift. */
export function formatDate(isoDate: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(`${isoDate}T00:00:00Z`))
}

/** "10:00:00" → "10:00" */
export const formatTime = (time: string) => time.slice(0, 5)

/** An instant shown in Dutch time, e.g. "1 Dec 2026, 10:15". */
export function formatDateTime(instant: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    timeZone: 'Europe/Amsterdam',
  }).format(new Date(instant))
}

/** 90 → "1 h 30 min" */
export function formatDuration(minutes: number): string {
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return [hours ? `${hours} h` : null, rest ? `${rest} min` : null].filter(Boolean).join(' ') || '0 min'
}

/** "1012RJ" → "1012 RJ" */
export const formatPostcode = (postcode: string) =>
  postcode.length === 6 ? `${postcode.slice(0, 4)} ${postcode.slice(4)}` : postcode

export function formatAddress(address: Address): string {
  const number = address.addition ? `${address.houseNumber}-${address.addition}` : `${address.houseNumber}`
  return `${address.street} ${number}, ${formatPostcode(address.postcode)} ${address.city}`
}
