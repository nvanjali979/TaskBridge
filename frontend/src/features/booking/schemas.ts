import { z } from 'zod'

export const POSTCODE_PATTERN = /^[1-9][0-9]{3}\s?[A-Za-z]{2}$/

/** Form values are strings as typed; they are converted to the API shape on submit. */
export const bookingSchema = z.object({
  description: z
    .string()
    .trim()
    .min(10, 'Describe the job in at least 10 characters')
    .max(2000, 'Use at most 2000 characters'),
  urgency: z.enum(['STANDARD', 'URGENT']),
  date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Choose a date'),
  windowStart: z.string().min(1, 'Choose an arrival window'),
  postcode: z.string().trim().regex(POSTCODE_PATTERN, 'Enter a Dutch postcode, e.g. 1012 AB'),
  houseNumber: z.string().trim().regex(/^[1-9][0-9]{0,4}$/, 'Enter a house number'),
  addition: z.string().trim().max(10, 'Use at most 10 characters'),
})

export type BookingFormValues = z.infer<typeof bookingSchema>

export type BookingField = keyof BookingFormValues

/** The fields validated before leaving each wizard step. */
export const STEP_FIELDS: BookingField[][] = [
  ['description', 'urgency'],
  ['date', 'windowStart'],
  ['postcode', 'houseNumber', 'addition'],
  [],
]

/** Maps a server-side field name to the wizard step that shows it. */
export function stepForServerField(field: string): number {
  const formField = field.startsWith('address.') ? field.slice('address.'.length) : field
  const index = STEP_FIELDS.findIndex((fields) => (fields as string[]).includes(formField))
  return index === -1 ? 0 : index
}

export function normalisePostcode(postcode: string): string {
  return postcode.replace(/\s/g, '').toUpperCase()
}
