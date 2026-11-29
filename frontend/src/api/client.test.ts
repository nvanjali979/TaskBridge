import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch, setUnauthorizedHandler, tokenStore } from './client'

function mockFetch(status: number, body?: unknown) {
  const response = new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
  return vi.spyOn(globalThis, 'fetch').mockResolvedValue(response)
}

function headersOfCall(fetchMock: ReturnType<typeof mockFetch>, index = 0): Record<string, string> {
  const init = fetchMock.mock.calls[index]![1]
  return (init?.headers ?? {}) as Record<string, string>
}

afterEach(() => {
  vi.restoreAllMocks()
  setUnauthorizedHandler(null)
})

describe('apiFetch', () => {
  it('sends the bearer token and parses JSON', async () => {
    tokenStore.set('abc')
    const fetchMock = mockFetch(200, { ok: true })

    await expect(apiFetch('/thing')).resolves.toEqual({ ok: true })

    expect(fetchMock.mock.calls[0]![0]).toBe('/api/thing')
    expect(headersOfCall(fetchMock).Authorization).toBe('Bearer abc')
  })

  it('does not send the token when auth is false', async () => {
    tokenStore.set('abc')
    const fetchMock = mockFetch(200, {})

    await apiFetch('/auth/login', { method: 'POST', body: {}, auth: false })

    expect(headersOfCall(fetchMock).Authorization).toBeUndefined()
  })

  it('turns problem details into an ApiError with field errors', async () => {
    mockFetch(400, { title: 'Validation failed', detail: 'One or more fields are invalid.', errors: { email: 'bad' } })

    const error = await apiFetch('/x').catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(400)
    expect((error as ApiError).message).toBe('One or more fields are invalid.')
    expect((error as ApiError).fieldErrors).toEqual({ email: 'bad' })
  })

  it('calls the unauthorized handler when a signed-in request gets 401', async () => {
    tokenStore.set('expired')
    const handler = vi.fn()
    setUnauthorizedHandler(handler)
    mockFetch(401, { title: 'Unauthorized' })

    await expect(apiFetch('/auth/me')).rejects.toBeInstanceOf(ApiError)
    expect(handler).toHaveBeenCalledOnce()
  })

  it('does not sign out on a failed login (401 without token)', async () => {
    const handler = vi.fn()
    setUnauthorizedHandler(handler)
    mockFetch(401, { detail: 'Invalid email or password.' })

    await expect(apiFetch('/auth/login', { method: 'POST', body: {}, auth: false })).rejects.toThrow(
      'Invalid email or password.',
    )
    expect(handler).not.toHaveBeenCalled()
  })

  it('reports network failures as ApiError with status 0', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'))

    const error = (await apiFetch('/x').catch((e: unknown) => e)) as ApiError
    expect(error.status).toBe(0)
    expect(error.problem.title).toBe('Network error')
  })
})
