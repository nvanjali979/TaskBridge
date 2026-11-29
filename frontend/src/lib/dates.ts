import type { Urgency } from '../api/types'

const ZONE = 'Europe/Amsterdam'

/** Mirrors the backend booking rules; the server re-checks everything. */
export const LEAD_TIME_HOURS: Record<Urgency, number> = { STANDARD: 12, URGENT: 1 }
export const MAX_DAYS_AHEAD = 60

/** Today's date in the Netherlands, "YYYY-MM-DD". */
export function todayInAmsterdam(now: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: ZONE }).format(now)
}

export function addDays(isoDate: string, days: number): string {
  const date = new Date(`${isoDate}T00:00:00Z`)
  date.setUTCDate(date.getUTCDate() + days)
  return date.toISOString().slice(0, 10)
}

/** Current Dutch wall-clock time as minutes since the epoch, treating it as if it were UTC. */
function amsterdamWallClockMinutes(now: Date): number {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(now)
  const get = (type: string) => parts.find((p) => p.type === type)!.value
  return Date.parse(`${get('year')}-${get('month')}-${get('day')}T${get('hour')}:${get('minute')}:00Z`) / 60000
}

/** Whether an arrival window starts too soon to be booked with this urgency. */
export function isWindowTooSoon(date: string, windowStart: string, urgency: Urgency, now: Date = new Date()): boolean {
  const windowMinutes = Date.parse(`${date}T${windowStart.slice(0, 5)}:00Z`) / 60000
  return windowMinutes - amsterdamWallClockMinutes(now) < LEAD_TIME_HOURS[urgency] * 60
}
