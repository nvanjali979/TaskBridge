import { useDebouncedValue } from '../../lib/useDebouncedValue'
import { useAddressLookup } from './hooks'
import { normalisePostcode, POSTCODE_PATTERN } from './schemas'

/**
 * Looks up a Dutch address as the user types (debounced), once the postcode and house number
 * look valid. Used by the booking form and the worker profile.
 */
export function useVerifiedAddress(postcode: string, houseNumber: string, addition: string) {
  const input = useDebouncedValue(
    {
      postcode: POSTCODE_PATTERN.test(postcode.trim()) ? normalisePostcode(postcode) : '',
      houseNumber: /^[1-9][0-9]{0,4}$/.test(houseNumber.trim()) ? Number(houseNumber.trim()) : null,
      addition: addition.trim().toUpperCase(),
    },
    400,
  )
  const lookup = useAddressLookup(input.postcode, input.houseNumber, input.addition)
  return {
    data: lookup.data,
    error: lookup.error,
    isFetching: lookup.isFetching,
    ready: input.postcode !== '' && input.houseNumber !== null,
  }
}

export type VerifiedAddress = ReturnType<typeof useVerifiedAddress>
