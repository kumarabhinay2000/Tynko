import type {
  AiChatResponse,
  ApiErrorResponse,
  AuthResponse,
  LinkAnalysisResponse,
  PagedAuditResponse,
  PagedUrlResponse,
  RagAskResponse,
  ShortUrlResponse,
  SystemInfoResponse,
  UserProfile,
} from '../types/url'

const AUTH_API_BASE = '/api/auth'
const URL_API_BASE = '/api/urls'
const AI_API_BASE = '/api/ai'
const AUDIT_API_BASE = '/api/audit'
const SYSTEM_API_BASE = '/api/system'
const TOKEN_STORAGE_KEY = 'urlshorter_jwt'

export function getStoredToken(): string | null {
  try {
    return window.localStorage.getItem(TOKEN_STORAGE_KEY)
  } catch {
    return null
  }
}

export function setStoredToken(token: string): void {
  try {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, token)
  } catch {
    // Ignore storage failures in restricted contexts.
  }
}

export function clearStoredToken(): void {
  try {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY)
  } catch {
    // Ignore storage failures.
  }
}

function authHeaders(extra?: Record<string, string>): Record<string, string> {
  const token = getStoredToken()
  return {
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...extra,
  }
}

async function extractErrorMessage(response: Response): Promise<string> {
  try {
    const body = (await response.json()) as ApiErrorResponse
    if (body.message) {
      return body.message
    }
  } catch {
    // Fall back to friendly HTTP status descriptions when no JSON message is present.
  }

  if (response.status === 401) {
    return 'Your session has expired. Please sign in again.'
  }
  if (response.status === 403) {
    return 'You do not have permission to perform this action.'
  }
  if (response.status === 429) {
    return 'Too many requests right now. Please wait a moment and try again.'
  }
  if (response.status >= 500) {
    return 'Unable to reach the service right now. Please try again shortly.'
  }
  return `Request could not be completed (HTTP ${response.status}).`
}

async function apiFetch(input: string, init?: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(input, {
      ...init,
      headers: authHeaders(init?.headers as Record<string, string> | undefined),
    })
  } catch {
    throw new Error('Network connection failed. Check that the backend service is running.')
  }

  if (response.status === 401) {
    clearStoredToken()
  }
  if (!response.ok) {
    throw new Error(await extractErrorMessage(response))
  }
  return response
}

async function postJson<TResponse>(url: string, payload: unknown): Promise<TResponse> {
  const response = await apiFetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(payload),
  })
  return (await response.json()) as TResponse
}

export interface OtpMessageResponse {
  message: string
  email: string
}

export async function requestRegistrationOtp(
  username: string,
  email: string,
  password: string,
): Promise<OtpMessageResponse> {
  return postJson<OtpMessageResponse>(`${AUTH_API_BASE}/register/request-otp`, {
    username,
    email,
    password,
  })
}

export async function verifyRegistrationOtp(
  email: string,
  otp: string,
): Promise<AuthResponse> {
  const result = await postJson<AuthResponse>(`${AUTH_API_BASE}/register/verify-otp`, {
    email,
    otp,
  })
  setStoredToken(result.token)
  return result
}

export async function resendRegistrationOtp(
  email: string,
): Promise<OtpMessageResponse> {
  return postJson<OtpMessageResponse>(`${AUTH_API_BASE}/register/resend-otp`, {
    email,
  })
}

export async function requestPasswordResetOtp(
  email: string,
): Promise<OtpMessageResponse> {
  return postJson<OtpMessageResponse>(`${AUTH_API_BASE}/forgot-password`, {
    email,
  })
}

export async function resetPasswordWithOtp(
  email: string,
  otp: string,
  newPassword: string,
): Promise<OtpMessageResponse> {
  return postJson<OtpMessageResponse>(`${AUTH_API_BASE}/reset-password`, {
    email,
    otp,
    newPassword,
  })
}

export async function loginWithGoogle(idToken: string): Promise<AuthResponse> {
  const result = await postJson<AuthResponse>(`${AUTH_API_BASE}/google`, {
    idToken,
  })
  setStoredToken(result.token)
  return result
}

export async function registerUser(
  username: string,
  email: string,
  password: string,
): Promise<AuthResponse> {
  const result = await postJson<AuthResponse>(`${AUTH_API_BASE}/register`, {
    username,
    email,
    password,
  })
  setStoredToken(result.token)
  return result
}

export async function loginUser(
  usernameOrEmail: string,
  password: string,
): Promise<AuthResponse> {
  const result = await postJson<AuthResponse>(`${AUTH_API_BASE}/login`, {
    usernameOrEmail,
    password,
  })
  setStoredToken(result.token)
  return result
}

export async function logoutUser(): Promise<void> {
  const token = getStoredToken()
  try {
    if (token) {
      await fetch(`${AUTH_API_BASE}/logout`, {
        method: 'POST',
        headers: authHeaders(),
      })
    }
  } catch {
    // Clear local session regardless of transient network errors on sign out.
  } finally {
    clearStoredToken()
  }
}

export async function fetchCurrentUser(): Promise<UserProfile> {
  const response = await apiFetch(`${AUTH_API_BASE}/me`)
  return (await response.json()) as UserProfile
}

export async function fetchSystemInfo(): Promise<SystemInfoResponse> {
  let response: Response
  try {
    response = await fetch(`${SYSTEM_API_BASE}/info`)
  } catch {
    throw new Error('Unable to reach backend configuration endpoint.')
  }
  if (!response.ok) {
    throw new Error(await extractErrorMessage(response))
  }
  return (await response.json()) as SystemInfoResponse
}

export async function createShortUrl(
  originalUrl: string,
  customSlug?: string,
  enrichWithAi = true,
  expiresAt?: string | null,
): Promise<ShortUrlResponse> {
  return postJson<ShortUrlResponse>(URL_API_BASE, {
    originalUrl,
    customSlug: customSlug?.trim() || null,
    enrichWithAi,
    expiresAt: expiresAt ?? null,
  })
}

export async function fetchRecentUrls(
  page = 0,
  size = 10,
  query?: string,
): Promise<PagedUrlResponse> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  })
  const trimmed = query?.trim()
  if (trimmed) {
    params.set('query', trimmed)
  }
  const response = await apiFetch(`${URL_API_BASE}?${params.toString()}`)
  return (await response.json()) as PagedUrlResponse
}

export async function fetchShortUrlDetails(shortCode: string): Promise<ShortUrlResponse> {
  const response = await apiFetch(`${URL_API_BASE}/${encodeURIComponent(shortCode)}`)
  return (await response.json()) as ShortUrlResponse
}

export async function updateShortUrl(
  shortCode: string,
  payload: {
    originalUrl?: string
    expiresAt?: string | null
    clearExpiration?: boolean
  },
): Promise<ShortUrlResponse> {
  const response = await apiFetch(`${URL_API_BASE}/${encodeURIComponent(shortCode)}`, {
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(payload),
  })
  return (await response.json()) as ShortUrlResponse
}

export async function deleteShortUrl(shortCode: string): Promise<void> {
  await apiFetch(`${URL_API_BASE}/${encodeURIComponent(shortCode)}`, {
    method: 'DELETE',
  })
}

export async function analyzeUrl(originalUrl: string): Promise<LinkAnalysisResponse> {
  return postJson<LinkAnalysisResponse>(`${AI_API_BASE}/analyze`, { originalUrl })
}

export async function askRag(question: string, topK = 4): Promise<RagAskResponse> {
  return postJson<RagAskResponse>(`${AI_API_BASE}/ask`, { question, topK })
}

export async function sendAiChat(
  message: string,
  conversationId: string,
): Promise<AiChatResponse> {
  return postJson<AiChatResponse>(`${AI_API_BASE}/chat`, { message, conversationId })
}

export async function fetchAuditLogs(
  page = 0,
  size = 15,
  eventType?: string,
): Promise<PagedAuditResponse> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  })
  const trimmed = eventType?.trim()
  if (trimmed) {
    params.set('eventType', trimmed)
  }
  const response = await apiFetch(`${AUDIT_API_BASE}?${params.toString()}`)
  return (await response.json()) as PagedAuditResponse
}
