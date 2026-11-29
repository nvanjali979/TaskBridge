export type Role = 'CUSTOMER' | 'WORKER' | 'ADMIN'

export interface User {
  id: string
  email: string
  fullName: string
  phone: string | null
  role: Role
}

export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresAt: string
  user: User
}

export type WorkerStatus = 'PENDING_VERIFICATION' | 'ACTIVE' | 'SUSPENDED'

export interface WorkerProfile {
  status: WorkerStatus
}

// ---- Catalogue and pricing ----

export interface Service {
  code: string
  name: string
  description: string
  defaultDurationMinutes: number
  /** Lowest standard price, including BTW, in EUR. */
  fromPrice: number
  requiredCertification: string | null
}

export interface ArrivalWindowOption {
  /** Local Dutch time, "HH:mm:ss". */
  start: string
  end: string
  outOfHours: boolean
}

export type Urgency = 'STANDARD' | 'URGENT'

export interface PriceEstimate {
  calloutFee: number
  labour: number
  surcharges: { type: 'URGENT' | 'OUT_OF_HOURS' | 'WEEKEND'; multiplier: number }[]
  net: number
  vatRate: number
  vat: number
  /** Including BTW. */
  total: number
  low: number
  high: number
  durationMinutes: number
}

// ---- Addresses ----

export interface Address {
  /** Normalised, e.g. "1012RJ". */
  postcode: string
  houseNumber: number
  addition: string | null
  street: string
  city: string
}

export interface GeocodedAddress extends Address {
  latitude: number
  longitude: number
}

// ---- Bookings ----

export type BookingStatus =
  | 'REQUESTED'
  | 'MATCHING'
  | 'OFFERED'
  | 'CONFIRMED'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'UNASSIGNED'
  | 'CANCELLED'
  | 'EXPIRED'

export interface Booking {
  id: string
  reference: string
  service: { code: string; name: string }
  description: string
  urgency: Urgency
  status: BookingStatus
  cancellable: boolean
  arrivalWindow: {
    start: string
    end: string
    /** Local Dutch date, "YYYY-MM-DD". */
    date: string
    startTime: string
    endTime: string
  }
  estimatedDurationMinutes: number
  address: Address
  price: { currency: 'EUR'; net: number; vat: number; total: number; low: number; high: number }
  /** The assigned professional, once they have accepted. */
  professional: { name: string; phone: string | null } | null
  createdAt: string
  history: { from: BookingStatus | null; to: BookingStatus; reason: string | null; at: string }[]
}

export interface CreateBookingRequest {
  serviceCode: string
  description: string
  urgency: Urgency
  date: string
  windowStart: string
  address: { postcode: string; houseNumber: number; addition?: string }
}

// ---- Worker profile and offers ----

export type ExperienceLevel = 'JUNIOR' | 'SKILLED' | 'EXPERT'

export interface WorkerProfileDetail {
  status: WorkerStatus
  /** Has a base location, at least one skill and at least one working day. */
  complete: boolean
  baseAddress: Address | null
  maxTravelKm: number
  maxDailyJobs: number
  skills: { serviceCode: string; experienceLevel: ExperienceLevel; certificationRef: string | null }[]
  /** dayOfWeek: 1 = Monday ... 7 = Sunday; times "HH:mm:ss" in Dutch time. */
  workingHours: { dayOfWeek: number; start: string; end: string }[]
}

export interface UpdateWorkerProfileRequest {
  baseAddress: { postcode: string; houseNumber: number; addition?: string }
  maxTravelKm: number
  maxDailyJobs: number
  skills: { serviceCode: string; experienceLevel: ExperienceLevel; certificationRef?: string }[]
  workingHours: { dayOfWeek: number; start: string; end: string }[]
}

export type OfferStatus = 'OFFERED' | 'ACCEPTED' | 'DECLINED' | 'EXPIRED' | 'WITHDRAWN'

export interface WorkerOffer {
  id: string
  status: OfferStatus
  offeredAt: string
  expiresAt: string
  distanceKm: number
  score: { skill: number; availability: number; distance: number; rating: number; workload: number; total: number }
  job: {
    bookingId: string
    reference: string
    serviceCode: string
    serviceName: string
    description: string
    urgency: Urgency
    status: BookingStatus
    date: string
    windowStart: string
    windowEnd: string
    estimatedDurationMinutes: number
    /** Postcode digits and city only, e.g. "1012 Amsterdam". */
    area: string
    /** Estimated job value excluding BTW, EUR. */
    jobValueNet: number
    /** Only once this worker has accepted the job. */
    address: string | null
    customerName: string | null
    customerPhone: string | null
  }
}
