import type { UserProfile } from '../types/url'

interface ProfileDropdownProps {
  user: UserProfile | null
  isLoggingOut: boolean
  onOpenProfile: () => void
  onOpenSettings: () => void
  onLogin: () => void
  onLogout: () => void
  onClose: () => void
}

export function ProfileDropdown({
  user,
  isLoggingOut,
  onOpenProfile,
  onOpenSettings,
  onLogin,
  onLogout,
  onClose,
}: ProfileDropdownProps) {
  return (
    <div className="profile-dropdown-panel" role="menu" aria-label="Account navigation">
      {user ? (
        <>
          <div className="profile-dropdown-header">
            <span className="profile-dropdown-name">@{user.username}</span>
            <span className="profile-dropdown-email">{user.email}</span>
          </div>

          <button
            type="button"
            role="menuitem"
            className="profile-dropdown-item"
            onClick={() => {
              onOpenProfile()
              onClose()
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
            </svg>
            <span>Profile</span>
          </button>

          <button
            type="button"
            role="menuitem"
            className="profile-dropdown-item"
            onClick={() => {
              onOpenSettings()
              onClose()
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z" />
              <path strokeLinecap="round" strokeLinejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z" />
            </svg>
            <span>Settings</span>
          </button>

          <div className="profile-dropdown-divider" />

          <button
            type="button"
            role="menuitem"
            className="profile-dropdown-item profile-dropdown-item--danger"
            disabled={isLoggingOut}
            onClick={() => {
              onClose()
              onLogout()
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1" />
            </svg>
            <span>{isLoggingOut ? 'Signing out...' : 'Log Out'}</span>
          </button>
        </>
      ) : (
        <>
          <div className="profile-dropdown-header">
            <span className="profile-dropdown-name">Guest Account</span>
            <span className="profile-dropdown-email">Sign in to manage saved links</span>
          </div>

          <button
            type="button"
            role="menuitem"
            className="profile-dropdown-item"
            onClick={() => {
              onLogin()
              onClose()
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
            </svg>
            <span>Profile</span>
          </button>

          <button
            type="button"
            role="menuitem"
            className="profile-dropdown-item"
            onClick={() => {
              onLogin()
              onClose()
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z" />
              <path strokeLinecap="round" strokeLinejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z" />
            </svg>
            <span>Settings</span>
          </button>

          <div className="profile-dropdown-divider" />

          <button
            type="button"
            role="menuitem"
            className="profile-dropdown-item profile-dropdown-item--accent"
            onClick={() => {
              onLogin()
              onClose()
            }}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" d="M11 16l-4-4m0 0l4-4m-4 4h14m-5 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h7a3 3 0 013 3v1" />
            </svg>
            <span>Log In</span>
          </button>
        </>
      )}
    </div>
  )
}
