import { z } from 'zod'
import type {
  ExperienceLevel,
  Service,
  UpdateWorkerProfileRequest,
  WorkerProfileDetail,
} from '../../api/types'
import { normalisePostcode, POSTCODE_PATTERN } from '../booking/schemas'

export const DAY_NAMES = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']
export const EXPERIENCE_LABEL: Record<ExperienceLevel, string> = {
  JUNIOR: 'Junior (under 2 years)',
  SKILLED: 'Skilled (2–5 years)',
  EXPERT: 'Expert (5+ years)',
}

/** Half-hour steps from 06:00 to 23:00. */
export const TIME_OPTIONS = Array.from({ length: 35 }, (_, i) => {
  const minutes = 6 * 60 + i * 30
  return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
})

export const workerProfileSchema = z
  .object({
    postcode: z.string().trim().regex(POSTCODE_PATTERN, 'Enter a Dutch postcode, e.g. 1012 AB'),
    houseNumber: z.string().trim().regex(/^[1-9][0-9]{0,4}$/, 'Enter a house number'),
    addition: z.string().trim().max(10, 'Use at most 10 characters'),
    maxTravelKm: z.number().int().min(1).max(100),
    maxDailyJobs: z.number().int().min(1).max(10),
    skills: z.array(
      z.object({
        serviceCode: z.string(),
        name: z.string(),
        requiresCertification: z.boolean(),
        enabled: z.boolean(),
        experienceLevel: z.enum(['JUNIOR', 'SKILLED', 'EXPERT']),
        certificationRef: z.string().trim().max(60, 'Use at most 60 characters'),
      }),
    ),
    hours: z.array(
      z.object({
        dayOfWeek: z.number().int().min(1).max(7),
        enabled: z.boolean(),
        start: z.string(),
        end: z.string(),
      }),
    ),
  })
  .superRefine((values, ctx) => {
    if (!values.skills.some((s) => s.enabled)) {
      ctx.addIssue({ code: 'custom', path: ['skills'], message: 'Choose at least one service you offer' })
    }
    values.skills.forEach((skill, index) => {
      if (skill.enabled && skill.requiresCertification && !skill.certificationRef) {
        ctx.addIssue({
          code: 'custom',
          path: ['skills', index, 'certificationRef'],
          message: `${skill.name} requires a certification number`,
        })
      }
    })
    if (!values.hours.some((h) => h.enabled)) {
      ctx.addIssue({ code: 'custom', path: ['hours'], message: 'Choose at least one working day' })
    }
    values.hours.forEach((hours, index) => {
      if (hours.enabled && hours.end <= hours.start) {
        ctx.addIssue({ code: 'custom', path: ['hours', index, 'end'], message: 'Must be after the start time' })
      }
    })
  })

export type WorkerProfileFormValues = z.infer<typeof workerProfileSchema>

/** Form values from the saved profile; new workers get sensible defaults (Mon–Fri, 08:00–18:00). */
export function toFormValues(profile: WorkerProfileDetail, services: Service[]): WorkerProfileFormValues {
  const hasHours = profile.workingHours.length > 0
  return {
    postcode: profile.baseAddress ? profile.baseAddress.postcode : '',
    houseNumber: profile.baseAddress ? String(profile.baseAddress.houseNumber) : '',
    addition: profile.baseAddress?.addition ?? '',
    maxTravelKm: profile.maxTravelKm,
    maxDailyJobs: profile.maxDailyJobs,
    skills: services.map((service) => {
      const saved = profile.skills.find((s) => s.serviceCode === service.code)
      return {
        serviceCode: service.code,
        name: service.name,
        requiresCertification: service.requiredCertification !== null,
        enabled: !!saved,
        experienceLevel: saved?.experienceLevel ?? 'SKILLED',
        certificationRef: saved?.certificationRef ?? '',
      }
    }),
    hours: DAY_NAMES.map((_, index) => {
      const dayOfWeek = index + 1
      const saved = profile.workingHours.find((h) => h.dayOfWeek === dayOfWeek)
      return {
        dayOfWeek,
        enabled: saved ? true : !hasHours && dayOfWeek <= 5,
        start: saved ? saved.start.slice(0, 5) : '08:00',
        end: saved ? saved.end.slice(0, 5) : '18:00',
      }
    }),
  }
}

export function toRequest(values: WorkerProfileFormValues): UpdateWorkerProfileRequest {
  return {
    baseAddress: {
      postcode: normalisePostcode(values.postcode),
      houseNumber: Number(values.houseNumber),
      addition: values.addition || undefined,
    },
    maxTravelKm: values.maxTravelKm,
    maxDailyJobs: values.maxDailyJobs,
    skills: values.skills
      .filter((s) => s.enabled)
      .map((s) => ({
        serviceCode: s.serviceCode,
        experienceLevel: s.experienceLevel,
        certificationRef: s.certificationRef || undefined,
      })),
    workingHours: values.hours
      .filter((h) => h.enabled)
      .map((h) => ({ dayOfWeek: h.dayOfWeek, start: h.start, end: h.end })),
  }
}
