import { useState, type SubmitEvent } from 'react'
import {
  loginUser,
  requestRegistrationOtp,
  resendRegistrationOtp,
  verifyRegistrationOtp,
} from '../api/urlApi'
import type { SystemInfoResponse, UserProfile } from '../types/url'

interface AuthPanelProps {
  mode: 'login' | 'register'
  onModeChange: (mode: 'login' | 'register') => void
  onAuthenticated: (user: UserProfile) => void
  systemInfo: SystemInfoResponse | null
  noticeMessage?: string | null
}

export function AuthPanel({
  mode,
  onModeChange,
  onAuthenticated,
  systemInfo,
  noticeMessage = null,
}: AuthPanelProps) {
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [otpCode, setOtpCode] = useState('')
  const [otpStage, setOtpStage] = useState<'form' | 'verify'>('form')

  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isResending, setIsResending] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [successInfo, setSuccessInfo] = useState<string | null>(null)

  const minUser = systemInfo?.usernameMinLength
  const minPass = systemInfo?.passwordMinLength

  const switchMode = (newMode: 'login' | 'register') => {
    onModeChange(newMode)
    setError(null)
    setSuccessInfo(null)
    setOtpStage('form')
    setOtpCode('')
  }

  const handleLoginSubmit = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!username.trim() || !password) {
      setError('Please enter your username or email and password.')
      return
    }

    setError(null)
    setSuccessInfo(null)
    setIsSubmitting(true)

    try {
      const response = await loginUser(username.trim(), password)
      onAuthenticated(response.user)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in right now.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleRegisterOtpRequest = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!username.trim()) {
      setError('Please choose a username.')
      return
    }
    if (!email.trim()) {
      setError('Please enter your email address.')
      return
    }
    if (!password) {
      setError('Please enter a password.')
      return
    }

    setError(null)
    setSuccessInfo(null)
    setIsSubmitting(true)

    try {
      const response = await requestRegistrationOtp(username.trim(), email.trim(), password)
      setSuccessInfo(response.message || 'Verification code sent to ' + email.trim())
      setOtpStage('verify')
      setOtpCode('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to send verification code.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleVerifyOtpSubmit = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    const cleanOtp = otpCode.trim()
    if (!cleanOtp) {
      setError('Please enter the 6-digit verification code.')
      return
    }
    if (cleanOtp.length !== 6 || !/^\d{6}$/.test(cleanOtp)) {
      setError('Verification code must be exactly 6 numeric digits.')
      return
    }

    setError(null)
    setSuccessInfo(null)
    setIsSubmitting(true)

    try {
      const response = await verifyRegistrationOtp(email.trim(), cleanOtp)
      onAuthenticated(response.user)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Invalid or expired verification code.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleResendOtp = async () => {
    if (!email.trim() || isResending) {
      return
    }
    setError(null)
    setSuccessInfo(null)
    setIsResending(true)

    try {
      const response = await resendRegistrationOtp(email.trim())
      setSuccessInfo(response.message || 'A new verification code was sent to ' + email.trim())
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to resend code right now.')
    } finally {
      setIsResending(false)
    }
  }

  if (mode === 'login') {
    return (
      <div className="glass-card" id="auth-card">
        <h3 className="card-heading">Sign in to your account</h3>
        <p className="card-sub">
          Manage saved short links, semantic search, and audit records.
        </p>

        {noticeMessage && !error && (
          <div className="banner-info" style={{ marginBottom: 14 }} role="status">
            {noticeMessage}
          </div>
        )}

        {error && (
          <div className="banner-error" role="alert" style={{ marginBottom: 14 }}>
            {error}
          </div>
        )}

        <form className="form-stack" onSubmit={handleLoginSubmit} noValidate>
          <div className="field-group">
            <label className="field-label" htmlFor="auth-username">
              Username or email
            </label>
            <input
              id="auth-username"
              type="text"
              className="text-input"
              placeholder="Enter username or email"
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              disabled={isSubmitting}
              autoComplete="username"
              required
            />
          </div>

          <div className="field-group">
            <label className="field-label" htmlFor="auth-password">
              Password
            </label>
            <input
              id="auth-password"
              type="password"
              className="text-input"
              placeholder="Enter password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              disabled={isSubmitting}
              autoComplete="current-password"
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
            {isSubmitting ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <div className="auth-switch-prompt">
          <span>New user? </span>
          <button
            type="button"
            className="auth-link-btn"
            onClick={() => switchMode('register')}
          >
            Register here
          </button>
        </div>
      </div>
    )
  }

  if (otpStage === 'verify') {
    return (
      <div className="glass-card" id="auth-card">
        <h3 className="card-heading">Verify your email</h3>
        <p className="card-sub">
          We sent a 6-digit verification code to your email address.
        </p>

        {successInfo && (
          <div className="banner-info" style={{ marginBottom: 14 }} role="status">
            {successInfo}
          </div>
        )}

        {error && (
          <div className="banner-error" role="alert" style={{ marginBottom: 14 }}>
            {error}
          </div>
        )}

        <form className="form-stack" onSubmit={handleVerifyOtpSubmit} noValidate>
          <div className="field-group">
            <label className="field-label" htmlFor="auth-otp">
              6-Digit Verification Code
            </label>
            <input
              id="auth-otp"
              type="text"
              inputMode="numeric"
              pattern="[0-9]*"
              maxLength={6}
              className="text-input auth-otp-input"
              placeholder="000000"
              value={otpCode}
              onChange={(event) => setOtpCode(event.target.value.replace(/\D/g, ''))}
              disabled={isSubmitting}
              autoFocus
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
            {isSubmitting ? 'Verifying code...' : 'Verify and Complete Login'}
          </button>
        </form>

        <div className="auth-secondary-actions">
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setOtpStage('form')
              setError(null)
              setSuccessInfo(null)
            }}
          >
            Edit Registration Info
          </button>

          <button
            type="button"
            className="auth-link-btn"
            onClick={() => void handleResendOtp()}
            disabled={isResending}
          >
            {isResending ? 'Resending code...' : 'Resend Code'}
          </button>
        </div>

        <div className="auth-switch-prompt" style={{ marginTop: 20 }}>
          <span>Already have an account? </span>
          <button
            type="button"
            className="auth-link-btn"
            onClick={() => switchMode('login')}
          >
            Sign In here
          </button>
        </div>
      </div>
    )
  }

  return (
    <div className="glass-card" id="auth-card">
      <h3 className="card-heading">Create your account</h3>
      <p className="card-sub">
        Enter your details below to receive a secure email verification code.
      </p>

      {noticeMessage && !error && (
        <div className="banner-info" style={{ marginBottom: 14 }} role="status">
          {noticeMessage}
        </div>
      )}

      {error && (
        <div className="banner-error" role="alert" style={{ marginBottom: 14 }}>
          {error}
        </div>
      )}

      <form className="form-stack" onSubmit={handleRegisterOtpRequest} noValidate>
        <div className="field-group">
          <label className="field-label" htmlFor="auth-username">
            Username
          </label>
          <input
            id="auth-username"
            type="text"
            className="text-input"
            placeholder="Choose a username"
            value={username}
            onChange={(event) => setUsername(event.target.value)}
            disabled={isSubmitting}
            minLength={minUser}
            autoComplete="username"
            required
          />
        </div>

        <div className="field-group">
          <label className="field-label" htmlFor="auth-email">
            Email address
          </label>
          <input
            id="auth-email"
            type="email"
            className="text-input"
            placeholder="Enter email address"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            disabled={isSubmitting}
            autoComplete="email"
            required
          />
        </div>

        <div className="field-group">
          <label className="field-label" htmlFor="auth-password">
            {minPass ? `Password (at least ${minPass} characters)` : 'Password'}
          </label>
          <input
            id="auth-password"
            type="password"
            className="text-input"
            placeholder="Enter password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            disabled={isSubmitting}
            minLength={minPass}
            autoComplete="new-password"
            required
          />
        </div>

        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
          {isSubmitting ? 'Sending verification code...' : 'Continue with Email OTP'}
        </button>
      </form>

      <div className="auth-switch-prompt">
        <span>Already have an account? </span>
        <button
          type="button"
          className="auth-link-btn"
          onClick={() => switchMode('login')}
        >
          Sign In here
        </button>
      </div>
    </div>
  )
}
