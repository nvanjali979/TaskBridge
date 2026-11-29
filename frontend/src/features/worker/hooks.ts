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

/** Polls so new offers appear without a page reload. */
export function useWorkerOffers(enabled: boolean) {
  return useQuery({
    queryKey: workerKeys.offers,
    queryFn: workerApi.offers,
    enabled,
    refetchInterval: 15_000,
  })
}
