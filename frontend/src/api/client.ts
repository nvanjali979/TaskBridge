/** RFC 9457 problem details, as returned by the backend for every error. */
export interface ProblemDetail {
  type?: string
  title?: string
  status?: number
  detail?: string
  /** Field name to message, present on validation errors. */
  errors?: Record<string, string>
}

export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail

  constructor(status: number, problem: ProblemDetail) {
    super(problem.detail ?? problem.title ?? `Request failed (${status})`)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }

  get fieldErrors(): Record<string, string> {
    return this.problem.errors ?? {}
  }
}

const TOKEN_KEY = 'taskbridge.accessToken'

export const tokenStore = {
  get: (): string | null => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

let unauthorizedHandler: (() => void) | null = null

/** Called when an authenticated request is rejected with 401 (expired or invalid token). */
export function setUnauthorizedHandler(handler: (() => void) | null) {
  unauthorizedHandler = handler
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  /** Send the bearer token. Defaults to true. */
  auth?: boolean
  headers?: Record<string, string>
}

export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, auth = true } = options
  const headers: Record<string, string> = { Accept: 'application/json', ...options.headers }
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const token = auth ? tokenStore.get() : null
  if (token) headers.Authorization = `Bearer ${token}`

  let response: Response
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, {
      title: 'Network error',
      detail: 'Cannot reach TaskBridge. Check your connection and try again.',
    })
  }

  if (!response.ok) {
    const problem = await readProblem(response)
    if (response.status === 401 && token) unauthorizedHandler?.()
    throw new ApiError(response.status, problem)
  }

  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

async function readProblem(response: Response): Promise<ProblemDetail> {
  try {
    const data = (await response.json()) as ProblemDetail
    return { status: response.status, ...data }
  } catch {
    return {
      status: response.status,
      title: response.statusText || 'Request failed',
      detail: response.status >= 500 ? 'Something went wrong on our side. Please try again.' : undefined,
    }
  }
}
