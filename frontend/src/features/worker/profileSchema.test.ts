import { describe, expect, it } from 'vitest'
import type { Service, WorkerProfileDetail } from '../../api/types'
import { toFormValues, toRequest, workerProfileSchema } from './profileSchema'

const SERVICES: Service[] = [
  { code: 'PLUMBING', name: 'Plumbing', description: '', defaultDurationMinutes: 90, fromPrice: 131, requiredCertification: null },
  { code: 'BOILER', name: 'Boiler maintenance', description: '', defaultDurationMinutes: 60, fromPrice: 133, requiredCertification: 'CO_SAFETY' },
]

const NEW_PROFILE: WorkerProfileDetail = {
  status: 'ACTIVE',
  complete: false,
  baseAddress: null,
  maxTravelKm: 15,
  maxDailyJobs: 4,
  skills: [],
  workingHours: [],
}

function validValues() {
  const values = toFormValues(NEW_PROFILE, SERVICES)
  values.postcode = '1016 AA'
  values.houseNumber = '12'
  values.skills[0]!.enabled = true
  return values
}

describe('worker profile form', () => {
  it('defaults new workers to weekdays 08:00–18:00 and no services', () => {
    const values = toFormValues(NEW_PROFILE, SERVICES)
    expect(values.hours.filter((h) => h.enabled).map((h) => h.dayOfWeek)).toEqual([1, 2, 3, 4, 5])
    expect(values.skills.every((s) => !s.enabled)).toBe(true)
  })

  it('accepts a complete profile and converts it to the API shape', () => {
    const values = validValues()
    expect(workerProfileSchema.safeParse(values).success).toBe(true)
    expect(toRequest(values)).toEqual({
      baseAddress: { postcode: '1016AA', houseNumber: 12, addition: undefined },
      maxTravelKm: 15,
      maxDailyJobs: 4,
      skills: [{ serviceCode: 'PLUMBING', experienceLevel: 'SKILLED', certificationRef: undefined }],
      workingHours: [1, 2, 3, 4, 5].map((dayOfWeek) => ({ dayOfWeek, start: '08:00', end: '18:00' })),
    })
  })

  it('requires at least one service', () => {
    const values = validValues()
    values.skills[0]!.enabled = false
    const result = workerProfileSchema.safeParse(values)
    expect(result.error?.issues.map((i) => i.path)).toContainEqual(['skills'])
  })

  it('requires a certification number for boiler work', () => {
    const values = validValues()
    values.skills[1]!.enabled = true
    const result = workerProfileSchema.safeParse(values)
    expect(result.error?.issues.map((i) => i.path)).toContainEqual(['skills', 1, 'certificationRef'])
  })

  it('requires the end time after the start time', () => {
    const values = validValues()
    values.hours[0]!.end = '07:00'
    const result = workerProfileSchema.safeParse(values)
    expect(result.error?.issues.map((i) => i.path)).toContainEqual(['hours', 0, 'end'])
  })

  it('restores a saved profile', () => {
    const values = toFormValues(
      {
        ...NEW_PROFILE,
        complete: true,
        baseAddress: { postcode: '1016AA', houseNumber: 12, addition: 'A', street: 'Prinsengracht', city: 'Amsterdam' },
        skills: [{ serviceCode: 'BOILER', experienceLevel: 'EXPERT', certificationRef: 'CO-1' }],
        workingHours: [{ dayOfWeek: 6, start: '09:00:00', end: '13:00:00' }],
      },
      SERVICES,
    )
    expect(values.addition).toBe('A')
    expect(values.skills[1]).toMatchObject({ enabled: true, experienceLevel: 'EXPERT', certificationRef: 'CO-1' })
    expect(values.hours.filter((h) => h.enabled)).toEqual([{ dayOfWeek: 6, enabled: true, start: '09:00', end: '13:00' }])
  })
})
