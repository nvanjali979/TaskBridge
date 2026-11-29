/**
 * Feature switches. Keep in step with the backend settings named in each comment.
 */
export const FEATURES = {
  /**
   * Automatic matching and job offers to workers (backend: taskbridge.assignment.enabled).
   * When false, workers only choose the services they offer and bookings are not offered to anyone.
   */
  jobOffers: true,
} as const
