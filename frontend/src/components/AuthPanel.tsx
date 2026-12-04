import { useEffect, useRef, useState, type SubmitEvent } from 'react'
import {
  loginUser,
  loginWithGoogle,
  requestPasswordResetOtp,
  requestRegistrationOtp,
  resendRegistrationOtp,
  resetPasswordWithOtp,
  verifyRegistrationOtp,
} from '../api/urlApi'
import type { SystemInfoResponse, UserProfile } from '../types/url'

interface GoogleCredentialResponse {
  credential?: string
}

interface GoogleAccountsIdApi {
  initialize: (options: {
    client_id: string
    callback: (response: GoogleCredentialResponse) => void
  }) => void
  renderButton: (
    parent: HTMLElement,
    options: {
      theme?: 'outline' | 'filled_blue' | 'filled_black'
      size?: 'large' | 'medium' | 'small'
      text?: 'signin_with' | 'signup_with' | 'continue_with'
      shape?: 'rectangular' | 'pill'
      width?: number
    },
  ) => void
}

declare global {
  interface Window {
    google?: {
      accounts?: {
        id?: GoogleAccountsIdApi
      }
    }
  }
}

interface AuthPanelProps {
  mode: 'login' | 'register'
  onModeChange: (mode: 'login' | 'register') => void
  onAuthenticated: (user: UserProfile) => void
  systemInfo: SystemInfoResponse | null
  noticeMessage?: string | null
}

function GoogleIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
      <path
        fill="#EA4335"
        d="M12 10.2v3.9h5.5c-.24 1.25-.96 2.31-2.04 3.02l3.3 2.56c1.92-1.77 3.04-4.38 3.04-7.48 0-.72-.06-1.41-.18-2.08H12z"
      />
      <path
        fill="#34A853"
        d="M12 22c2.75 0 5.06-.91 6.75-2.47l-3.3-2.56c-.91.61-2.08.97-3.45.97-2.65 0-4.9-1.79-5.7-4.2l-3.41 2.63C4.57 19.72 8.01 22 12 22z"
      />
      <path
        fill="#FBBC05"
        d="M6.3 13.74A5.99 5.99 0 0 1 5.98 12c0-.6.11-1.19.32-1.74L2.89 7.63A10 10 0 0 0 2 12c0 1.61.39 3.13 1.09 4.37l3.21-2.63z"
      />
      <path
        fill="#4285F4"
        d="M12 6.06c1.5 0 2.84.52 3.9 1.53l2.92-2.92C17.05 2.99 14.74 2 12 2 8.01 2 4.57 4.28 2.89 7.63l3.41 2.63C7.1 7.85 9.35 6.06 12 6.06z"
      />
    </svg>
  )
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

  const [forgotStage, setForgotStage] = useState<'none' | 'email' | 'reset'>('none')
  const [resetEmail, setResetEmail] = useState('')
  const [resetOtp, setResetOtp] = useState('')
  const [newPassword, setNewPassword] = useState('')

  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isResending, setIsResending] = useState(false)
  const [isGoogleReady, setIsGoogleReady] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [successInfo, setSuccessInfo] = useState<string | null>(null)

  const googleBtnRef = useRef<HTMLDivElement | null>(null)
  const onAuthenticatedRef = useRef(onAuthenticated)

  useEffect(() => {
    onAuthenticatedRef.current = onAuthenticated
  }, [onAuthenticated])

  const minUser = systemInfo?.usernameMinLength
  const minPass = systemInfo?.passwordMinLength
  const googleClientId = systemInfo?.googleAuthEnabled ? systemInfo.googleClientId : null

  useEffect(() => {
    if (!googleClientId || forgotStage !== 'none' || otpStage !== 'form') {
      return
    }

    let cancelled = false
    const renderGoogleButton = () => {
      const idApi = window.google?.accounts?.id
      const target = googleBtnRef.current
      if (cancelled || !idApi || !target) {
        return
      }
      idApi.initialize({
        client_id: googleClientId,
        callback: (response) => {
          if (!response.credential) {
            setError('Google did not return a valid credential. Please try again.')
            return
          }
          setError(null)
          setSuccessInfo(null)
          setIsSubmitting(true)
          void loginWithGoogle(response.credential)
            .then((authRes) => {
              onAuthenticatedRef.current(authRes.user)
            })
            .catch((err: unknown) => {
              setError(err instanceof Error ? err.message : 'Unable to sign in with Google right now.')
            })
            .finally(() => {
              setIsSubmitting(false)
            })
        },
      })
      target.innerHTML = ''
      idApi.renderButton(target, {
        theme: 'outline',
        size: 'large',
        text: mode === 'register' ? 'signup_with' : 'signin_with',
        shape: 'rectangular',
        width: 340,
      })
      setIsGoogleReady(true)
    }

    if (window.google?.accounts?.id) {
      renderGoogleButton()
      return () => {
        cancelled = true
      }
    }

    const existingScript = document.querySelector<HTMLScriptElement>(
      'script[src="https://accounts.google.com/gsi/client"]',
    )
    if (existingScript) {
      existingScript.addEventListener('load', renderGoogleButton)
      return () => {
        cancelled = true
        existingScript.removeEventListener('load', renderGoogleButton)
      }
    }

    const script = document.createElement('script')
    script.src = 'https://accounts.google.com/gsi/client'
    script.async = true
    script.defer = true
    script.addEventListener('load', renderGoogleButton)
    document.head.appendChild(script)

    return () => {
      cancelled = true
      script.removeEventListener('load', renderGoogleButton)
    }
  }, [forgotStage, googleClientId, mode, otpStage])

  const switchMode = (newMode: 'login' | 'register') => {
    onModeChange(newMode)
    setError(null)
    setSuccessInfo(null)
    setOtpStage('form')
    setForgotStage('none')
    setOtpCode('')
  }

  const openForgotPassword = () => {
    setError(null)
    setSuccessInfo(null)
    setResetOtp('')
    setNewPassword('')
    if (username.includes('@')) {
      setResetEmail(username.trim())
    }
    setForgotStage('email')
  }

  const handleFallbackGoogleClick = () => {
    setError(null)
    setSuccessInfo(
      'Google Sign-In requires GOOGLE_CLIENT_ID in your backend .env file. Add your Google Web Client ID and restart the backend to sign in with Google.',
    )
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

  const handleForgotPasswordRequest = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!resetEmail.trim()) {
      setError('Please enter your registered email address.')
      return
    }

    setError(null)
    setSuccessInfo(null)
    setIsSubmitting(true)

    try {
      const response = await requestPasswordResetOtp(resetEmail.trim())
      setSuccessInfo(response.message || 'Password reset code sent to ' + resetEmail.trim())
      setResetOtp('')
      setNewPassword('')
      setForgotStage('reset')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to send reset code right now.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleResetPasswordSubmit = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    const cleanOtp = resetOtp.trim()
    if (!cleanOtp) {
      setError('Please enter the 6-digit reset code.')
      return
    }
    if (cleanOtp.length !== 6 || !/^\d{6}$/.test(cleanOtp)) {
      setError('Verification code must be exactly 6 numeric digits.')
      return
    }
    if (!newPassword) {
      setError('Please enter a new password.')
      return
    }

    setError(null)
    setSuccessInfo(null)
    setIsSubmitting(true)

    try {
      const response = await resetPasswordWithOtp(resetEmail.trim(), cleanOtp, newPassword)
      setForgotStage('none')
      setPassword('')
      setResetOtp('')
      setNewPassword('')
      onModeChange('login')
      setSuccessInfo(
        response.message || 'Password reset successfully. You can now sign in with your new password.',
      )
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to reset password right now.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleResendResetOtp = async () => {
    if (!resetEmail.trim() || isResending) {
      return
    }
    setError(null)
    setSuccessInfo(null)
    setIsResending(true)

    try {
      const response = await requestPasswordResetOtp(resetEmail.trim())
      setSuccessInfo(response.message || 'A new password reset code was sent to ' + resetEmail.trim())
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to resend reset code right now.')
    } finally {
      setIsResending(false)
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

  const renderGoogleSection = (label: string) => (
    <>
      <div className="auth-divider" aria-hidden="true">
        <span>or</span>
      </div>
      {googleClientId ? (
        <div className="auth-google-slot">
          <div ref={googleBtnRef} />
          {!isGoogleReady && (
            <button
              type="button"
              className="auth-google-btn"
              disabled
            >
              <GoogleIcon />
              <span>Loading Google Sign-In...</span>
            </button>
          )}
        </div>
      ) : (
        <button
          type="button"
          className="auth-google-btn"
          onClick={handleFallbackGoogleClick}
          disabled={isSubmitting}
        >
          <GoogleIcon />
          <span>{label}</span>
        </button>
      )}
    </>
  )

  if (forgotStage === 'email') {
    return (
      <div className="glass-card" id="auth-card">
        <h3 className="card-heading">Reset your password</h3>
        <p className="card-sub">
          Enter your registered email address to receive a 6-digit reset code.
        </p>

        {error && (
          <div className="banner-error" role="alert" style={{ marginBottom: 14 }}>
            {error}
          </div>
        )}

        <form className="form-stack" onSubmit={handleForgotPasswordRequest} noValidate>
          <div className="field-group">
            <label className="field-label" htmlFor="reset-email">
              Registered email address
            </label>
            <input
              id="reset-email"
              type="email"
              className="text-input"
              placeholder="you@example.com"
              value={resetEmail}
              onChange={(event) => setResetEmail(event.target.value)}
              disabled={isSubmitting}
              autoComplete="email"
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
            {isSubmitting ? 'Sending reset code...' : 'Send Reset Code'}
          </button>
        </form>

        <div className="auth-switch-prompt">
          <button
            type="button"
            className="auth-link-btn"
            onClick={() => switchMode('login')}
          >
            Back to Sign In
          </button>
        </div>
      </div>
    )
  }

  if (forgotStage === 'reset') {
    return (
      <div className="glass-card" id="auth-card">
        <h3 className="card-heading">Create new password</h3>
        <p className="card-sub">
          Enter the 6-digit code sent to {resetEmail} and choose a new password.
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

        <form className="form-stack" onSubmit={handleResetPasswordSubmit} noValidate>
          <div className="field-group">
            <label className="field-label" htmlFor="reset-otp">
              6-Digit Reset Code
            </label>
            <input
              id="reset-otp"
              type="text"
              inputMode="numeric"
              pattern="[0-9]*"
              maxLength={6}
              className="text-input auth-otp-input"
              placeholder="000000"
              value={resetOtp}
              onChange={(event) => setResetOtp(event.target.value.replace(/\D/g, ''))}
              disabled={isSubmitting}
              autoFocus
              required
            />
          </div>

          <div className="field-group">
            <label className="field-label" htmlFor="reset-new-password">
              {minPass ? `New Password (at least ${minPass} characters)` : 'New Password'}
            </label>
            <input
              id="reset-new-password"
              type="password"
              className="text-input"
              placeholder="Enter new password"
              value={newPassword}
              onChange={(event) => setNewPassword(event.target.value)}
              disabled={isSubmitting}
              minLength={minPass}
              autoComplete="new-password"
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
            {isSubmitting ? 'Updating password...' : 'Reset Password'}
          </button>
        </form>

        <div className="auth-secondary-actions">
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setForgotStage('email')
              setError(null)
              setSuccessInfo(null)
            }}
          >
            Change Email
          </button>

          <button
            type="button"
            className="auth-link-btn"
            onClick={() => void handleResendResetOtp()}
            disabled={isResending}
          >
            {isResending ? 'Resending code...' : 'Resend Code'}
          </button>
        </div>

        <div className="auth-switch-prompt" style={{ marginTop: 20 }}>
          <button
            type="button"
            className="auth-link-btn"
            onClick={() => switchMode('login')}
          >
            Back to Sign In
          </button>
        </div>
      </div>
    )
  }

  if (mode === 'login') {
    return (
      <div className="glass-card" id="auth-card">
        <h3 className="card-heading">Sign in to your account</h3>
        <p className="card-sub">
          Manage saved short links, semantic search, and audit records.
        </p>

        {(successInfo || noticeMessage) && !error && (
          <div className="banner-info" style={{ marginBottom: 14 }} role="status">
            {successInfo || noticeMessage}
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
            <div className="auth-label-row">
              <label className="field-label" htmlFor="auth-password">
                Password
              </label>
              <button
                type="button"
                className="auth-link-btn auth-forgot-btn"
                onClick={openForgotPassword}
              >
                Forgot password?
              </button>
            </div>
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

        {renderGoogleSection('Continue with Google')}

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

      {(successInfo || noticeMessage) && !error && (
        <div className="banner-info" style={{ marginBottom: 14 }} role="status">
          {successInfo || noticeMessage}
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

      {renderGoogleSection('Continue with Google')}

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
