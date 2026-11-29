import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Booking } from '../../api/types'
import { bookingApi, type EstimateInput } from './bookingApi'

const HOUR = 60 * 60 * 1000

export const bookingKeys = {
  all: ['bookings'] as const,
  detail: (id: string) => ['bookings', id] as const,
}

export function useServices() {
  return useQuery({ queryKey: ['services'], queryFn: bookingApi.services, staleTime: HOUR })
}

export function useService(code: string) {
  return useQuery({ queryKey: ['services', code], queryFn: () => bookingApi.service(code), staleTime: HOUR })
}

export function useArrivalWindows() {
  return useQuery({ queryKey: ['arrival-windows'], queryFn: bookingApi.arrivalWindows, staleTime: HOUR })
}

export function usePriceEstimate(input: EstimateInput) {
  return useQuery({
    queryKey: ['estimate', input],
    queryFn: () => bookingApi.estimate(input),
    placeholderData: keepPreviousData,
    staleTime: 5 * 60 * 1000,
  })
}

export function useAddressLookup(postcode: string, houseNumber: number | null, addition: string) {
  return useQuery({
    queryKey: ['address', postcode, houseNumber, addition],
    queryFn: () => bookingApi.lookupAddress(postcode, houseNumber!, addition || undefined),
    enabled: houseNumber !== null && postcode !== '',
    retry: false,
    staleTime: HOUR,
  })
}

export function useBookings() {
  return useQuery({ queryKey: bookingKeys.all, queryFn: bookingApi.list })
}

const FINAL_STATUSES: Booking['status'][] = ['COMPLETED', 'CANCELLED', 'EXPIRED']

/** Polls while the booking can still change, so the customer sees matching progress live. */
export function useBooking(id: string) {
  return useQuery({
    queryKey: bookingKeys.detail(id),
    queryFn: () => bookingApi.get(id),
    refetchInterval: (query) => {
      const status = query.state.data?.status
      return status && !FINAL_STATUSES.includes(status) ? 10_000 : false
    },
  })
}

export function useCancelBooking(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (reason?: string) => bookingApi.cancel(id, reason),
    onSuccess: (booking: Booking) => {
      queryClient.setQueryData(bookingKeys.detail(id), booking)
      void queryClient.invalidateQueries({ queryKey: bookingKeys.all, exact: true })
    },
  })
}
