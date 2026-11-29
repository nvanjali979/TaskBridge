import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { UpdateWorkerProfileRequest } from '../../api/types'
import { workerApi } from './workerApi'

export const workerKeys = {
  profile: ['worker', 'profile'] as const,
  offers: ['worker', 'offers'] as const,
}

export function useWorkerProfile() {
  return useQuery({ queryKey: workerKeys.profile, queryFn: workerApi.profile })
}

export function useSaveWorkerProfile() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (request: UpdateWorkerProfileRequest) => workerApi.saveProfile(request),
    onSuccess: (profile) => queryClient.setQueryData(workerKeys.profile, profile),
  })
}

export type OfferAction = 'accept' | 'decline' | 'start' | 'complete'

/** Responds to an offer or moves an accepted job forward, then refreshes the list. */
export function useOfferAction() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({
      action,
      offerId,
      bookingId,
    }: {
      action: OfferAction
      offerId: string
      bookingId: string
    }): Promise<unknown> => {
      switch (action) {
        case 'accept':
          return workerApi.accept(offerId)
        case 'decline':
          return workerApi.decline(offerId)
        case 'start':
          return workerApi.startJob(bookingId)
        case 'complete':
          return workerApi.completeJob(bookingId)
      }
    },
    // Refresh on errors too: a 409 usually means the offer changed (expired, withdrawn) meanwhile.
    onSettled: () => queryClient.invalidateQueries({ queryKey: workerKeys.offers }),
  })
}

/** Polls so new offers appear without a page reload. */
export function useWorkerOffers(enabled: boolean) {
  return useQuery({
    queryKey: workerKeys.offers,
    queryFn: workerApi.offers,
    enabled,
    refetchInterval: 15_000,
  })
}
