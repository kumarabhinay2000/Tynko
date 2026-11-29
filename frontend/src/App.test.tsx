import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { App } from './App'
import { clearStoredToken } from './api/urlApi'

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
        return Promise.resolve(new Response('{}', { status: 200 }))
      }),
    )

    const { container } = render(<App />)

    await waitFor(() => {
      expect(screen.getByText('40 per min')).toBeTruthy()
      expect(screen.getByText('240 per min')).toBeTruthy()
    })

    // Home page checks:
    // 1. Auth form and registration prompts are NOT on the home page
    expect(screen.queryByText('Create your account')).toBeNull()
    expect(screen.queryByText('Sign in to your account')).toBeNull()
    expect(screen.queryByText('Create Account')).toBeNull()
    expect(screen.queryByText('Create Free Account')).toBeNull()
    expect(screen.queryByText('Back to Home')).toBeNull()

    // 2. Guest shortener card is rendered
    expect(screen.getByText('Shorten a URL')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Shorten URL' })).toBeTruthy()

    // 3. Navbar has Sign In button and Theme Toggle, but NO Overview/Workspace/Capabilities links
    const signInBtn = screen.getByRole('button', { name: 'Sign In' })
    expect(signInBtn).toBeTruthy()
    const themeBtn = screen.getByRole('button', { name: /Switch to light mode/ })
    expect(themeBtn).toBeTruthy()
    expect(screen.queryByLabelText('Primary navigation')).toBeNull()

    // Test Theme Toggle
    fireEvent.click(themeBtn)
    expect(document.documentElement.getAttribute('data-theme')).toBe('light')
    fireEvent.click(screen.getByRole('button', { name: /Switch to dark mode/ }))
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark')

    // 4. Liquid Hero Visualizer is rendered in place of static image
    expect(screen.getByLabelText(/Interactive URL Routing Visualization/)).toBeTruthy()

    // 5. How It Works and Features section is rendered (replacing old architecture specs)
    expect(screen.getByText('How Tynko Works')).toBeTruthy()
    expect(screen.getByText('Everything You Need to Share Smarter')).toBeTruthy()
    expect(screen.getByText('Instant QR Codes')).toBeTruthy()

    // 6. Comprehensive modern footer is rendered (replacing old footer)
    expect(screen.getByText('Swagger API Docs')).toBeTruthy()
    expect(screen.getByText('System Health Probe')).toBeTruthy()

    // Verify no forbidden AI hyphens or dots on home page
    expect(container.textContent ?? '').not.toMatch(/[—–·•]/)

    // Click "Sign In" in navbar
    fireEvent.click(signInBtn)

    // Dedicated Sign In Page checks:
    await waitFor(() => {
      expect(screen.getByText('Sign in to your account')).toBeTruthy()
      expect(screen.getByRole('button', { name: 'Back to Home' })).toBeTruthy()
      expect(screen.getByText('Register here')).toBeTruthy()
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
})
