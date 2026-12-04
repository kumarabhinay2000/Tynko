import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { App } from './App'
import { clearStoredToken, setStoredToken } from './api/urlApi'

describe('App landing and auth routing experience', () => {
  afterEach(() => {
    cleanup()
    clearStoredToken()
    vi.restoreAllMocks()
    window.location.hash = ''
  })

  const mockInfo = {
    serviceName: 'url-shorter-backend',
    maxUrlLength: 2048,
    slugMinLength: 3,
    slugMaxLength: 32,
    usernameMinLength: 3,
    passwordMinLength: 8,
    aiRequestsPerMinute: 20,
    shortenRequestsPerMinute: 40,
    redirectRequestsPerMinute: 240,
    aiStatus: {
      aiEnabled: true,
      vectorStoreAvailable: true,
      chatProvider: 'groq',
      embeddingProvider: 'none',
      chatModel: 'openai/gpt-oss-120b',
      embeddingModel: 'none',
      message: 'AI features ready',
    },
  }

  it('renders home page without auth card, and navigates to separate auth page with OTP registration', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((url: string) => {
        if (typeof url === 'string' && url.includes('/api/system/info')) {
          return Promise.resolve(
            new Response(JSON.stringify(mockInfo), {
              status: 200,
              headers: { 'Content-Type': 'application/json' },
            }),
          )
        }
        if (typeof url === 'string' && url.includes('/api/auth/register/request-otp')) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                message: 'Verification code sent to candidate@test.com',
                email: 'candidate@test.com',
              }),
              {
                status: 200,
                headers: { 'Content-Type': 'application/json' },
              },
            ),
          )
        }
        if (typeof url === 'string' && url.includes('/api/audit')) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                content: [],
                page: 0,
                size: 10,
                totalElements: 0,
                totalPages: 0,
                availableEventTypes: [],
              }),
              {
                status: 200,
                headers: { 'Content-Type': 'application/json' },
              },
            ),
          )
        }
        return Promise.resolve(new Response('{}', { status: 200 }))
      }),
    )

    const { container } = render(<App />)

    await waitFor(() => {
      expect(screen.getByText('Shorten a URL')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Shorten URL' })).toBeTruthy()
    })

    // Home page checks:
    // 1. Auth form and registration prompts are NOT on the home page
    expect(screen.queryByText('Create your account')).toBeNull()
    expect(screen.queryByText('Sign in to your account')).toBeNull()
    expect(screen.queryByText('Create Account')).toBeNull()
    expect(screen.queryByText('Create Free Account')).toBeNull()
    expect(screen.queryByText('Back to Home')).toBeNull()

    // 2. Clean shortener card with single-line hero headline and no 302 badge or clutter sections
    expect(screen.getByRole('heading', { name: 'Shorten, share, and track every link' })).toBeTruthy()
    expect(container.querySelector('.cuttly-hero-title-accent')?.textContent).toBe('track every link')
    expect(screen.queryByText('Instant 302 redirect')).toBeNull()
    expect(screen.queryByText('QR code')).toBeNull()
    expect(screen.queryByText('Link in bio')).toBeNull()
    expect(screen.queryByText('tynko.link')).toBeNull()
    expect(screen.queryByText(/Terms of Service/)).toBeNull()
    expect(screen.queryByText(/Custom alias & expiration/)).toBeNull()
    expect(screen.queryByText(/Extract metadata/)).toBeNull()
    expect(screen.queryByText('Suggest Metadata')).toBeNull()
    expect(screen.queryByText(/We work with modern platforms/)).toBeNull()
    expect(screen.queryByText(/help your business/)).toBeNull()
    expect(screen.queryByText(/Hundreds of people already trust us/)).toBeNull()
    expect(screen.queryByText(/Your questions/)).toBeNull()

    // 3. Navbar has Theme Toggle on left and Profile Icon on far right (no standalone Sign In button)
    expect(screen.queryByRole('button', { name: 'Sign In' })).toBeNull()
    const themeBtn = screen.getByRole('button', { name: /Switch to light mode/ })
    expect(themeBtn).toBeTruthy()
    const profileBtn = screen.getByRole('button', { name: 'Profile menu' })
    expect(profileBtn).toBeTruthy()
    expect(screen.queryByLabelText('Primary navigation')).toBeNull()

    // Test Theme Toggle
    fireEvent.click(themeBtn)
    expect(document.documentElement.getAttribute('data-theme')).toBe('light')
    fireEvent.click(screen.getByRole('button', { name: /Switch to dark mode/ }))
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark')

    // 4. Campaign Monitoring & Analytics network visualizer card and dark bottom CTA banner are removed
    expect(screen.queryByText('Campaign Monitoring & Analytics')).toBeNull()
    expect(screen.queryByLabelText(/Interactive URL Routing Visualization/)).toBeNull()
    expect(screen.queryByText(/to your audience and customers today/)).toBeNull()

    // 5. How It Works and Sticky Split-Scroll Features section are rendered with generated visuals
    expect(screen.getByText('How Tynko Works')).toBeTruthy()
    expect(screen.getByText('Everything You Need to Share Smarter')).toBeTruthy()
    expect(screen.getByText('Instant QR Codes')).toBeTruthy()
    expect(screen.getByAltText('Pasting a long URL into Tynko for instant compression')).toBeTruthy()
    expect(screen.getByAltText('Customizing a short URL slug and expiration countdown timer')).toBeTruthy()
    expect(screen.getByAltText('Scanning an instant Tynko QR code with a smartphone')).toBeTruthy()
    expect(container.querySelector('.cuttly-sticky-panel--mid')).toBeTruthy()
    expect(container.querySelector('.cuttly-pinned-stage')).toBeTruthy()
    expect(container.querySelector('#feature-card-links')?.className).toContain('cuttly-pinned-card--active')
    fireEvent.click(screen.getByRole('button', { name: /Instant QR Codes/ }))
    expect(container.querySelector('#feature-card-qr')?.className).toContain('cuttly-pinned-card--active')
    expect(container.querySelector('#feature-card-links')?.className).toContain('cuttly-pinned-card--inactive')

    // 6. Clean, simple footer is rendered without developer/internal clutter or copyright bar
    expect(screen.getByText('Shortener')).toBeTruthy()
    expect(screen.queryByText(/2026 Tynko\. All rights reserved/)).toBeNull()
    expect(screen.queryByText(/Turn long URLs into crisp/)).toBeNull()
    expect(screen.queryByText('Simple 3-Step Process')).toBeNull()
    expect(screen.queryByText(/Transform long, cumbersome/)).toBeNull()
    expect(screen.queryByText('Built for Speed and Reach')).toBeNull()
    expect(screen.queryByText('Developers')).toBeNull()
    expect(screen.queryByText('Swagger API Docs')).toBeNull()
    expect(screen.queryByText('System Health Probe')).toBeNull()
    expect(screen.queryByText(/Connected host/)).toBeNull()
    expect(screen.queryByText(/url-shorter-backend active/)).toBeNull()

    // Verify no forbidden AI hyphens or dots on home page
    expect(container.textContent ?? '').not.toMatch(/[—–·•]/)

    // Hover Profile Icon to lazy-load dropdown menu (Profile, Settings, Log In)
    fireEvent.mouseEnter(profileBtn.parentElement!)
    await waitFor(() => {
      expect(screen.getByRole('menuitem', { name: 'Profile' })).toBeTruthy()
      expect(screen.getByRole('menuitem', { name: 'Settings' })).toBeTruthy()
      expect(screen.getByRole('menuitem', { name: 'Log In' })).toBeTruthy()
    })

    // Click "Log In" in dropdown menu
    fireEvent.click(screen.getByRole('menuitem', { name: 'Log In' }))

    // Dedicated Sign In Page checks:
    await waitFor(() => {
      expect(screen.getByText('Sign in to your account')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Back to Home' })).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Forgot password?' })).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Continue with Google' })).toBeTruthy()
      expect(screen.getByText('Register here')).toBeTruthy()
    })

    // Test Forgot Password flow from Sign In page
    fireEvent.click(screen.getByRole('button', { name: 'Forgot password?' }))
    await waitFor(() => {
      expect(screen.getByText('Reset your password')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Send Reset Code' })).toBeTruthy()
    })
    fireEvent.click(screen.getByRole('button', { name: 'Back to Sign In' }))
    await waitFor(() => {
      expect(screen.getByText('Sign in to your account')).toBeTruthy()
    })

    // Home elements should not be visible in auth page
    expect(screen.queryByText('Shorten a URL')).toBeNull()
    expect(screen.queryByText('Overview')).toBeNull()

    // Verify no forbidden AI hyphens or dots on sign in page
    expect(container.textContent ?? '').not.toMatch(/[—–·•]/)

    // Click "Register here" text link inside the sign in card
    fireEvent.click(screen.getByText('Register here'))

    // Dedicated Register Page checks:
    await waitFor(() => {
      expect(screen.getByText('Create your account')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Continue with Email OTP' })).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Continue with Google' })).toBeTruthy()
      expect(screen.getByText('Sign In here')).toBeTruthy()
    })

    // Fill in registration form
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'candidate' } })
    fireEvent.change(screen.getByLabelText('Email address'), { target: { value: 'candidate@test.com' } })
    fireEvent.change(screen.getByLabelText(/Password/), { target: { value: 'password123' } })

    // Submit registration to request OTP
    fireEvent.click(screen.getByRole('button', { name: 'Continue with Email OTP' }))

    // OTP verification screen checks:
    await waitFor(() => {
      expect(screen.getByText('Verify your email')).toBeTruthy()
      expect(screen.getByText('6-Digit Verification Code')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Verify and Complete Login' })).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Resend Code' })).toBeTruthy()
    })

    // Verify no forbidden AI hyphens or dots on OTP page
    expect(container.textContent ?? '').not.toMatch(/[—–·•]/)

    // Click "Back to Home"
    fireEvent.click(screen.getByRole('button', { name: 'Back to Home' }))

    // Returned to home page
    await waitFor(() => {
      expect(screen.getByText('Shorten a URL')).toBeTruthy()
      expect(screen.queryByText('Verify your email')).toBeNull()
      expect(screen.queryByText('Sign in to your account')).toBeNull()
    })
  })

  it('shows shortened URL in a single row and toggles QR code on demand', async () => {
    setStoredToken('fake-jwt-token')

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((url: string, init?: RequestInit) => {
        if (typeof url === 'string' && url.includes('/api/system/info')) {
          return Promise.resolve(
            new Response(JSON.stringify(mockInfo), {
              status: 200,
              headers: { 'Content-Type': 'application/json' },
            }),
          )
        }
        if (typeof url === 'string' && url.includes('/api/auth/me')) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                id: 1,
                username: 'abhinay',
                email: 'abhinay@test.com',
                role: 'USER',
              }),
              {
                status: 200,
                headers: { 'Content-Type': 'application/json' },
              },
            ),
          )
        }
        if (typeof url === 'string' && url.includes('/api/urls') && init?.method === 'POST') {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                shortCode: 'abc123',
                shortUrl: 'http://localhost:8080/abc123',
                originalUrl: 'https://spring.io/projects/spring-ai',
                createdAt: '2026-12-02T02:15:00Z',
                expiresAt: null,
                expired: false,
                clickCount: 0,
                title: 'Spring AI',
                summary: 'AI framework for Java',
                category: 'Tech',
                tags: ['ai'],
                safetyStatus: 'SAFE',
                ragIndexed: false,
              }),
              {
                status: 201,
                headers: { 'Content-Type': 'application/json' },
              },
            ),
          )
        }
        if (typeof url === 'string' && url.includes('/api/urls')) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                content: [],
                page: 0,
                size: 10,
                totalElements: 0,
                totalPages: 0,
              }),
              {
                status: 200,
                headers: { 'Content-Type': 'application/json' },
              },
            ),
          )
        }
        if (typeof url === 'string' && url.includes('/api/audit')) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                content: [],
                page: 0,
                size: 10,
                totalElements: 0,
                totalPages: 0,
                availableEventTypes: [],
              }),
              {
                status: 200,
                headers: { 'Content-Type': 'application/json' },
              },
            ),
          )
        }
        return Promise.resolve(new Response('{}', { status: 200 }))
      }),
    )

    const { container } = render(<App />)

    await waitFor(() => {
      const profileBtn = screen.getByRole('button', { name: 'Profile menu' })
      expect(profileBtn).toBeTruthy()
      expect(profileBtn.getAttribute('title')).toBe('@abhinay')
    })

    // No standalone Log Out button in navbar
    expect(screen.queryByRole('button', { name: 'Log Out' })).toBeNull()

    // Workspace is NOT on the home page until profile is opened
    expect(container.querySelector('#workspace')).toBeNull()
    expect(screen.queryByText('Audit Log')).toBeNull()

    fireEvent.change(screen.getByLabelText('Paste a long URL'), {
      target: { value: 'https://spring.io/projects/spring-ai' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Shorten URL' }))

    await waitFor(() => {
      expect(screen.getByText('http://localhost:8080/abc123')).toBeTruthy()
      expect(screen.getByText('Copy link')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Show QR' })).toBeTruthy()
    })

    // QR Studio card is hidden by default until Show QR is clicked
    expect(screen.queryByRole('button', { name: 'Download PNG' })).toBeNull()
    expect(screen.queryByRole('button', { name: 'Download SVG' })).toBeNull()

    fireEvent.click(screen.getByRole('button', { name: 'Show QR' }))
    await waitFor(() => {
      expect(screen.getByText('Branded QR Studio')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Download PNG' })).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Download SVG' })).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Tynko Blue theme' })).toBeTruthy()
      expect(screen.getByLabelText('Tynko Logo')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Hide QR' })).toBeTruthy()
    })

    fireEvent.click(screen.getByRole('button', { name: 'Hide QR' }))
    expect(screen.queryByRole('button', { name: 'Download PNG' })).toBeNull()

    // Hovering Profile Icon reveals lazy menu with Profile, Settings, Log Out
    const loggedInProfileBtn = screen.getByRole('button', { name: 'Profile menu' })
    fireEvent.mouseEnter(loggedInProfileBtn.parentElement!)
    await waitFor(() => {
      expect(screen.getByText('@abhinay')).toBeTruthy()
      expect(screen.getByRole('menuitem', { name: 'Profile' })).toBeTruthy()
      expect(screen.getByRole('menuitem', { name: 'Settings' })).toBeTruthy()
      expect(screen.getByRole('menuitem', { name: 'Log Out' })).toBeTruthy()
    })

    // Clicking Profile opens Saved Links, Semantic Search & Assistant (without Settings/Audit Log tabs)
    fireEvent.click(screen.getByRole('menuitem', { name: 'Profile' }))
    await waitFor(() => {
      expect(container.querySelector('#workspace')).toBeTruthy()
      expect(screen.getByText('Saved Links')).toBeTruthy()
      expect(screen.getByText('Semantic Search')).toBeTruthy()
      expect(screen.getByText('Assistant')).toBeTruthy()
      expect(screen.queryByRole('tab', { name: 'Settings' })).toBeNull()
      expect(screen.queryByRole('tab', { name: 'Audit Log' })).toBeNull()
    })

    // Hovering Profile Icon and clicking Settings opens dedicated Settings page (without Switch to Light Mode)
    fireEvent.mouseEnter(screen.getByRole('button', { name: 'Profile menu' }).parentElement!)
    await waitFor(() => {
      expect(screen.getByRole('menuitem', { name: 'Settings' })).toBeTruthy()
    })
    fireEvent.click(screen.getByRole('menuitem', { name: 'Settings' }))
    await waitFor(() => {
      expect(container.querySelector('#settings')).toBeTruthy()
      expect(screen.getByText('Account Details')).toBeTruthy()
      expect(screen.getByText('Security & Activity Audit Log')).toBeTruthy()
      expect(screen.queryByRole('button', { name: /Switch to (Light|Dark) Mode/ })).toBeNull()
    })

    // Back to Home returns cleanly to hero shortener
    fireEvent.click(screen.getByRole('button', { name: 'Back to Home' }))
    await waitFor(() => {
      expect(container.querySelector('#workspace')).toBeNull()
      expect(container.querySelector('#settings')).toBeNull()
      expect(screen.getByText('Shorten a URL')).toBeTruthy()
    })
  })
})
