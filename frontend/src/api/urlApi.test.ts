import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  clearStoredToken,
  fetchAuditLogs,
  fetchShortUrlDetails,
  fetchSystemInfo,
  getStoredToken,
  logoutUser,
  registerUser,
  updateShortUrl,
} from './urlApi'

describe('urlApi client', () => {
  afterEach(() => {
    clearStoredToken()
    vi.restoreAllMocks()
  })

  it('stores JWT on registration and revokes on logout', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            token: 'jwt-abc-123',
            tokenType: 'Bearer',
            expiresInMs: 86400000,
            user: { id: 1, username: 'tester', email: 't@example.com', role: 'USER' },
          }),
          { status: 201, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(new Response(null, { status: 204 }))

    vi.stubGlobal('fetch', fetchMock)

    const auth = await registerUser('tester', 't@example.com', 'Password123!')
    expect(auth.user.username).toBe('tester')
    expect(getStoredToken()).toBe('jwt-abc-123')

    await logoutUser()
    expect(getStoredToken()).toBeNull()
    expect(fetchMock).toHaveBeenLastCalledWith(
      '/api/auth/logout',
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({ Authorization: 'Bearer jwt-abc-123' }),
      }),
    )
  })

  it('sends PATCH requests for updateShortUrl and exposes friendly HTTP errors', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            shortCode: 'spring',
            shortUrl: 'http://localhost:8080/spring',
            originalUrl: 'https://spring.io/projects/spring-ai',
            createdAt: '2026-11-29T00:00:00Z',
            expiresAt: null,
            expired: false,
            clickCount: 2,
            title: null,
            summary: null,
            category: null,
            tags: [],
            safetyStatus: null,
            ragIndexed: false,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(new Response('Server down', { status: 503 }))

    vi.stubGlobal('fetch', fetchMock)

    const updated = await updateShortUrl('spring', {
      originalUrl: 'https://spring.io/projects/spring-ai',
      clearExpiration: true,
    })
    expect(updated.originalUrl).toBe('https://spring.io/projects/spring-ai')
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/urls/spring',
      expect.objectContaining({ method: 'PATCH' }),
    )

    await expect(fetchSystemInfo()).rejects.toThrow(
      'Unable to reach the service right now. Please try again shortly.',
    )
  })

  it('fetches link details and filtered audit logs', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            shortCode: 'docs',
            shortUrl: 'http://localhost:8080/docs',
            originalUrl: 'https://spring.io/docs',
            createdAt: '2026-11-29T00:00:00Z',
            expiresAt: null,
            expired: false,
            clickCount: 7,
            title: 'Spring Docs',
            summary: null,
            category: 'Docs',
            tags: [],
            safetyStatus: 'SAFE',
            ragIndexed: true,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            content: [],
            page: 0,
            size: 10,
            totalElements: 0,
            totalPages: 0,
            availableEventTypes: ['URL_UPDATE'],
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      )

    vi.stubGlobal('fetch', fetchMock)

    const details = await fetchShortUrlDetails('docs')
    expect(details.clickCount).toBe(7)
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/urls/docs', expect.any(Object))

    const audit = await fetchAuditLogs(0, 10, 'URL_UPDATE')
    expect(audit.availableEventTypes).toEqual(['URL_UPDATE'])
    expect(fetchMock).toHaveBeenNthCalledWith(
      2,
      '/api/audit?page=0&size=10&eventType=URL_UPDATE',
      expect.any(Object),
    )
  })
})
