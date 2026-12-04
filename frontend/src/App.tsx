import { Suspense, lazy, useCallback, useEffect, useMemo, useRef, useState, type SubmitEvent } from 'react'
import {
  clearStoredToken,
  createShortUrl,
  deleteShortUrl,
  fetchCurrentUser,
  fetchRecentUrls,
  fetchSystemInfo,
  getStoredToken,
  logoutUser,
  updateShortUrl,
} from './api/urlApi'
import { AiChatPanel } from './components/AiChatPanel'
import { AuditPanel } from './components/AuditPanel'
import { AuthPanel } from './components/AuthPanel'
import { CopyButton } from './components/CopyButton'
import { CuttlyLandingSections } from './components/CuttlyLandingSections'
import { FooterSection } from './components/FooterSection'
import { LinkCard, type LinkUpdatePayload } from './components/LinkCard'
import { QrCodeCard } from './components/QrCodeCard'
import { RagSearchPanel } from './components/RagSearchPanel'
import { ThemeToggle } from './components/ThemeToggle'
import { useTheme } from './hooks/useTheme'
import type {
  ShortUrlResponse,
  SystemInfoResponse,
  UserProfile,
} from './types/url'
import './App.css'

const ProfileDropdown = lazy(() =>
  import('./components/ProfileDropdown').then((module) => ({
    default: module.ProfileDropdown,
  })),
)

type ProfileTab = 'recent' | 'rag' | 'chat'

const PAGE_SIZE = 10

export function App() {
  const { theme, toggleTheme } = useTheme()
  const [user, setUser] = useState<UserProfile | null>(null)
  const [currentView, setCurrentView] = useState<'home' | 'auth' | 'profile' | 'settings'>(() => {
    if (typeof window !== 'undefined') {
      const hash = window.location.hash.toLowerCase()
      if (hash === '#login' || hash === '#register' || hash === '#auth') {
        return 'auth'
      }
      if ((hash === '#profile' || hash === '#workspace') && getStoredToken()) {
        return 'profile'
      }
      if (hash === '#settings' && getStoredToken()) {
        return 'settings'
      }
    }
    return 'home'
  })
  const [authMode, setAuthMode] = useState<'login' | 'register'>('login')
  const [authNotice, setAuthNotice] = useState<string | null>(null)
  const [isCheckingAuth, setIsCheckingAuth] = useState(() => Boolean(getStoredToken()))

  const [isProfileMenuOpen, setIsProfileMenuOpen] = useState(false)
  const profileMenuRef = useRef<HTMLDivElement | null>(null)
  const closeMenuTimerRef = useRef<number | null>(null)

  const [systemInfo, setSystemInfo] = useState<SystemInfoResponse | null>(null)

  const [urlInput, setUrlInput] = useState('')
  const [latestResult, setLatestResult] = useState<ShortUrlResponse | null>(null)
  const [showQr, setShowQr] = useState(false)

  const [recentUrls, setRecentUrls] = useState<ShortUrlResponse[]>([])
  const [searchInput, setSearchInput] = useState('')
  const [appliedQuery, setAppliedQuery] = useState('')
  const queryRef = useRef('')
  const [page, setPage] = useState(0)
  const pageRef = useRef(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  const [activeTab, setActiveTab] = useState<ProfileTab>('recent')
  const [auditRefresh, setAuditRefresh] = useState(0)
  const [isLoadingList, setIsLoadingList] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isLoggingOut, setIsLoggingOut] = useState(false)
  const [deletingCode, setDeletingCode] = useState<string | null>(null)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const loadPage = useCallback(async (targetPage: number, queryOverride?: string) => {
    const activeQuery = queryOverride !== undefined ? queryOverride : queryRef.current
    queryRef.current = activeQuery
    setIsLoadingList(true)
    try {
      const data = await fetchRecentUrls(targetPage, PAGE_SIZE, activeQuery)
      setRecentUrls(data.content)
      setPage(data.page)
      pageRef.current = data.page
      setTotalPages(data.totalPages)
      setTotalElements(data.totalElements)
    } catch (error) {
      if (!getStoredToken()) {
        setUser(null)
      }
      setErrorMessage(error instanceof Error ? error.message : 'Could not load saved links.')
    } finally {
      setIsLoadingList(false)
    }
  }, [])

  useEffect(() => {
    let active = true

    const bootstrap = async () => {
      try {
        const info = await fetchSystemInfo()
        if (active) {
          setSystemInfo(info)
        }
      } catch {
        // Keep page usable even if metadata endpoint fails transiently.
      }

      if (getStoredToken()) {
        try {
          const profile = await fetchCurrentUser()
          if (active) {
            setUser(profile)
          }
        } catch {
          clearStoredToken()
          if (active) {
            setUser(null)
          }
        }
      }
      if (active) {
        setIsCheckingAuth(false)
      }
    }

    void bootstrap()
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    const handleHash = () => {
      const hash = window.location.hash.toLowerCase()
      if (hash === '#login') {
        setAuthMode('login')
        setCurrentView('auth')
      } else if (hash === '#register') {
        setAuthMode('register')
        setCurrentView('auth')
      } else if (hash === '#auth') {
        setCurrentView('auth')
      } else if (hash === '#profile' || hash === '#workspace') {
        if (getStoredToken()) {
          setCurrentView('profile')
          window.scrollTo({ top: 0, behavior: 'smooth' })
        } else {
          setCurrentView('home')
        }
      } else if (hash === '#settings') {
        if (getStoredToken()) {
          setCurrentView('settings')
          window.scrollTo({ top: 0, behavior: 'smooth' })
        } else {
          setCurrentView('home')
        }
      } else if (
        hash === '#overview' ||
        hash === '#capabilities' ||
        hash === ''
      ) {
        setCurrentView('home')
      }
    }

    window.addEventListener('hashchange', handleHash)
    return () => window.removeEventListener('hashchange', handleHash)
  }, [])

  useEffect(() => {
    if (!user) {
      return
    }
    let active = true

    const syncPage = async (targetPage: number) => {
      try {
        const data = await fetchRecentUrls(targetPage, PAGE_SIZE, queryRef.current)
        if (active) {
          setRecentUrls(data.content)
          setPage(data.page)
          pageRef.current = data.page
          setTotalPages(data.totalPages)
          setTotalElements(data.totalElements)
        }
      } catch {
        if (active && !getStoredToken()) {
          setUser(null)
        }
      }
    }

    void syncPage(0)

    const handleFocus = () => {
      void syncPage(pageRef.current)
    }
    window.addEventListener('focus', handleFocus)
    return () => {
      active = false
      window.removeEventListener('focus', handleFocus)
    }
  }, [user])

  const totalClicks = useMemo(
    () => recentUrls.reduce((acc, item) => acc + item.clickCount, 0),
    [recentUrls],
  )

  const navigateToAuth = (targetMode: 'login' | 'register', notice?: string) => {
    setAuthMode(targetMode)
    setAuthNotice(notice ?? null)
    setCurrentView('auth')
    if (typeof window !== 'undefined') {
      window.location.hash = `#${targetMode}`
      window.scrollTo({ top: 0, behavior: 'smooth' })
    }
  }

  const navigateToHome = () => {
    setCurrentView('home')
    if (typeof window !== 'undefined') {
      if (
        window.location.hash === '#login' ||
        window.location.hash === '#register' ||
        window.location.hash === '#auth' ||
        window.location.hash === '#profile' ||
        window.location.hash === '#workspace' ||
        window.location.hash === '#settings'
      ) {
        window.history.replaceState(null, '', window.location.pathname)
      }
      window.scrollTo({ top: 0, behavior: 'smooth' })
    }
  }

  const navigateToProfile = () => {
    if (!user) {
      navigateToAuth('login')
      return
    }
    setActiveTab('recent')
    setCurrentView('profile')
    if (typeof window !== 'undefined') {
      window.location.hash = '#profile'
      window.scrollTo({ top: 0, behavior: 'smooth' })
    }
  }

  const navigateToSettings = () => {
    if (!user) {
      navigateToAuth('login')
      return
    }
    setCurrentView('settings')
    if (typeof window !== 'undefined') {
      window.location.hash = '#settings'
      window.scrollTo({ top: 0, behavior: 'smooth' })
    }
  }

  const openProfileMenu = () => {
    if (closeMenuTimerRef.current !== null) {
      window.clearTimeout(closeMenuTimerRef.current)
      closeMenuTimerRef.current = null
    }
    setIsProfileMenuOpen(true)
  }

  const scheduleCloseProfileMenu = () => {
    if (closeMenuTimerRef.current !== null) {
      window.clearTimeout(closeMenuTimerRef.current)
    }
    closeMenuTimerRef.current = window.setTimeout(() => {
      setIsProfileMenuOpen(false)
    }, 160)
  }

  useEffect(() => {
    if (!isProfileMenuOpen) {
      return
    }

    const handleOutsideClick = (event: MouseEvent) => {
      if (profileMenuRef.current && !profileMenuRef.current.contains(event.target as Node)) {
        setIsProfileMenuOpen(false)
      }
    }

    const handleEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setIsProfileMenuOpen(false)
      }
    }

    document.addEventListener('mousedown', handleOutsideClick)
    document.addEventListener('keydown', handleEscape)
    return () => {
      document.removeEventListener('mousedown', handleOutsideClick)
      document.removeEventListener('keydown', handleEscape)
    }
  }, [isProfileMenuOpen])

  const handleLogout = async () => {
    setIsLoggingOut(true)
    await logoutUser()
    setUser(null)
    setCurrentView('home')
    if (typeof window !== 'undefined') {
      window.history.replaceState(null, '', window.location.pathname)
    }
    setRecentUrls([])
    setSearchInput('')
    setAppliedQuery('')
    queryRef.current = ''
    setLatestResult(null)
    setShowQr(false)
    setTotalElements(0)
    setTotalPages(0)
    setErrorMessage(null)
    setAuthNotice('Signed out cleanly and revoked active session token.')
    setIsLoggingOut(false)
  }

  const handleSubmit = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!user) {
      navigateToAuth('login', 'Sign in or create an account to save and track your short link.')
      return
    }

    const trimmed = urlInput.trim()
    if (!trimmed) {
      setErrorMessage('Please enter a valid web URL to shorten.')
      return
    }

    setErrorMessage(null)
    setIsSubmitting(true)

    try {
      const created = await createShortUrl(trimmed, '', true, null)
      setLatestResult(created)
      setShowQr(false)
      setUrlInput('')
      setAuditRefresh((n) => n + 1)
      await loadPage(0)

      window.setTimeout(() => {
        void loadPage(0)
      }, 2800)
    } catch (error) {
      if (!getStoredToken()) {
        setUser(null)
      }
      setErrorMessage(error instanceof Error ? error.message : 'Could not shorten that URL.')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleDelete = async (shortCode: string) => {
    setDeletingCode(shortCode)
    setErrorMessage(null)
    try {
      await deleteShortUrl(shortCode)
      if (latestResult?.shortCode === shortCode) {
        setLatestResult(null)
      }
      setAuditRefresh((n) => n + 1)
      const nextPage = recentUrls.length === 1 && page > 0 ? page - 1 : page
      await loadPage(nextPage)
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : 'Could not remove that short link.')
    } finally {
      setDeletingCode(null)
    }
  }

  const handleUpdate = async (shortCode: string, payload: LinkUpdatePayload) => {
    const updated = await updateShortUrl(shortCode, payload)
    if (latestResult?.shortCode === shortCode) {
      setLatestResult(updated)
    }
    setAuditRefresh((n) => n + 1)
    await loadPage(page)
  }

  const handleRefreshedLink = (fresh: ShortUrlResponse) => {
    setRecentUrls((prev) =>
      prev.map((item) => (item.shortCode === fresh.shortCode ? fresh : item)),
    )
    if (latestResult?.shortCode === fresh.shortCode) {
      setLatestResult(fresh)
    }
  }

  const handleFilterSubmit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmed = searchInput.trim()
    setAppliedQuery(trimmed)
    void loadPage(0, trimmed)
  }

  const handleClearFilter = () => {
    setSearchInput('')
    setAppliedQuery('')
    void loadPage(0, '')
  }

  const aiStatus = systemInfo?.aiStatus ?? null

  if (currentView === 'auth' && !user) {
    return (
      <div className="page-shell auth-page-shell">
        <div className="bg-canvas" aria-hidden="true">
          <div className="aurora-orb aurora-1" />
          <div className="aurora-orb aurora-2" />
          <div className="aurora-orb aurora-3" />
        </div>

        <header className="site-header">
          <div className="inner-wrap header-inner">
            <button
              type="button"
              className="brand-link brand-btn"
              onClick={navigateToHome}
            >
              <span className="brand-mark tynko-brand-mark">
                <img src="/tynko-icon.svg" alt="Tynko" className="tynko-nav-icon" width="28" height="28" />
              </span>
              <span className="brand-name-bold">Tynko</span>
            </button>

            <div className="header-actions">
              <ThemeToggle theme={theme} onToggle={toggleTheme} />
              <button
                type="button"
                className="btn btn-ghost"
                onClick={navigateToHome}
              >
                Back to Home
              </button>
            </div>
          </div>
        </header>

        <main className="auth-page-main">
          <div className="auth-page-container">
            <AuthPanel
              mode={authMode}
              onModeChange={(newMode) => {
                setAuthMode(newMode)
                if (typeof window !== 'undefined') {
                  window.location.hash = `#${newMode}`
                }
              }}
              onAuthenticated={(profile) => {
                setAuthNotice(null)
                setUser(profile)
                setCurrentView('home')
                if (typeof window !== 'undefined') {
                  window.history.replaceState(null, '', window.location.pathname)
                }
                setAuditRefresh((n) => n + 1)
              }}
              systemInfo={systemInfo}
              noticeMessage={authNotice}
            />
          </div>
        </main>
      </div>
    )
  }

  return (
    <div className="page-shell">
      <div className="bg-canvas" aria-hidden="true">
        <div className="aurora-orb aurora-1" />
        <div className="aurora-orb aurora-2" />
        <div className="aurora-orb aurora-3" />
      </div>

      <header className="site-header">
        <div className="inner-wrap header-inner">
          <button
            type="button"
            className="brand-link brand-btn"
            onClick={navigateToHome}
          >
            <span className="brand-mark tynko-brand-mark">
              <img src="/tynko-icon.svg" alt="Tynko" className="tynko-nav-icon" width="28" height="28" />
            </span>
            <span className="brand-name-bold">Tynko</span>
          </button>

          <div className="header-actions">
            <ThemeToggle theme={theme} onToggle={toggleTheme} />
            <div
              className="profile-menu-wrap"
              ref={profileMenuRef}
              onMouseEnter={openProfileMenu}
              onMouseLeave={scheduleCloseProfileMenu}
            >
              <button
                type="button"
                className={`profile-icon-btn ${user ? 'profile-icon-btn--signed-in' : ''} ${isProfileMenuOpen ? 'profile-icon-btn--open' : ''}`}
                onClick={() => setIsProfileMenuOpen((prev) => !prev)}
                aria-label="Profile menu"
                aria-haspopup="menu"
                aria-expanded={isProfileMenuOpen}
                title={user ? `@${user.username}` : 'Account menu'}
                disabled={isCheckingAuth}
              >
                {user ? (
                  <span className="profile-avatar-initials" aria-hidden="true">
                    {user.username.slice(0, 1).toUpperCase()}
                  </span>
                ) : (
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
                    <path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                  </svg>
                )}
              </button>

              {isProfileMenuOpen && (
                <Suspense
                  fallback={
                    <div className="profile-dropdown-panel profile-dropdown-loading" role="status">
                      Loading menu...
                    </div>
                  }
                >
                  <ProfileDropdown
                    user={user}
                    isLoggingOut={isLoggingOut}
                    onOpenProfile={navigateToProfile}
                    onOpenSettings={navigateToSettings}
                    onLogin={() => navigateToAuth('login')}
                    onLogout={() => void handleLogout()}
                    onClose={() => setIsProfileMenuOpen(false)}
                  />
                </Suspense>
              )}
            </div>
          </div>
        </div>
      </header>

      {currentView === 'profile' && user ? (
        <main className="profile-page-main">
          <section id="workspace" className="section-block">
            <div className="inner-wrap">
              <div className="profile-top-bar">
                <button
                  type="button"
                  className="btn btn-ghost"
                  onClick={navigateToHome}
                >
                  Back to Home
                </button>
              </div>

              <div className="section-header">
                <div>
                  <span className="section-kicker">Profile & Workspace</span>
                  <h1 className="section-title">
                    @{user.username} ({totalClicks} total clicks)
                  </h1>
                  <p className="section-desc">
                    {user.email} | Manage your saved links, semantic search, and AI assistant.
                  </p>
                </div>
              </div>

              <div className="glass-card">
                <div className="segmented-tabs" role="tablist" aria-label="Profile panels">
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'recent'}
                    className={`seg-btn ${activeTab === 'recent' ? 'seg-btn--active' : ''}`}
                    onClick={() => setActiveTab('recent')}
                  >
                    <span>Saved Links</span>
                    <span className="count-pill">{totalElements}</span>
                  </button>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'rag'}
                    className={`seg-btn ${activeTab === 'rag' ? 'seg-btn--active' : ''}`}
                    onClick={() => setActiveTab('rag')}
                  >
                    Semantic Search
                  </button>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'chat'}
                    className={`seg-btn ${activeTab === 'chat' ? 'seg-btn--active' : ''}`}
                    onClick={() => setActiveTab('chat')}
                  >
                    Assistant
                  </button>
                </div>

                {activeTab === 'recent' && (
                  <div className="tab-stage">
                    <form className="filter-bar" onSubmit={handleFilterSubmit} noValidate>
                      <label className="sr-only" htmlFor="filter-links-input">
                        Filter saved links
                      </label>
                      <input
                        id="filter-links-input"
                        type="search"
                        className="text-input"
                        placeholder="Filter by code, URL, title, or category"
                        value={searchInput}
                        onChange={(event) => setSearchInput(event.target.value)}
                      />
                      <button type="submit" className="btn btn-secondary">
                        Filter
                      </button>
                      {(appliedQuery || searchInput) && (
                        <button
                          type="button"
                          className="btn btn-ghost"
                          onClick={handleClearFilter}
                        >
                          Clear
                        </button>
                      )}
                    </form>

                    {isLoadingList ? (
                      <div className="skeleton-stack" aria-hidden="true">
                        <div className="skeleton-card" />
                        <div className="skeleton-card" />
                        <div className="skeleton-card" />
                      </div>
                    ) : recentUrls.length === 0 ? (
                      <div className="empty-state">
                        {appliedQuery
                          ? 'No saved links match this filter.'
                          : 'No short links created yet. Go to Home and shorten your first link.'}
                      </div>
                    ) : (
                      <>
                        <ul className="links-grid">
                          {recentUrls.map((item) => (
                            <LinkCard
                              key={item.shortCode}
                              item={item}
                              onDelete={(code) => void handleDelete(code)}
                              onUpdate={handleUpdate}
                              onRefreshed={handleRefreshedLink}
                              isDeleting={deletingCode === item.shortCode}
                            />
                          ))}
                        </ul>

                        {totalPages > 1 && (
                          <div className="pagination">
                            <button
                              type="button"
                              className="chip-btn"
                              disabled={page === 0}
                              onClick={() => void loadPage(page - 1)}
                            >
                              Previous
                            </button>
                            <span className="pagination-info">
                              Page {page + 1} of {totalPages}
                            </span>
                            <button
                              type="button"
                              className="chip-btn"
                              disabled={page + 1 >= totalPages}
                              onClick={() => void loadPage(page + 1)}
                            >
                              Next
                            </button>
                          </div>
                        )}
                      </>
                    )}
                  </div>
                )}

                {activeTab === 'rag' && (
                  <RagSearchPanel recentUrls={recentUrls} aiStatus={aiStatus} />
                )}

                {activeTab === 'chat' && (
                  <AiChatPanel
                    recentUrls={recentUrls}
                    aiStatus={aiStatus}
                    onLinksChanged={() => {
                      setAuditRefresh((n) => n + 1)
                      void loadPage(0)
                    }}
                  />
                )}
              </div>
            </div>
          </section>
        </main>
      ) : currentView === 'settings' && user ? (
        <main className="profile-page-main">
          <section id="settings" className="section-block">
            <div className="inner-wrap">
              <div className="profile-top-bar">
                <button
                  type="button"
                  className="btn btn-ghost"
                  onClick={navigateToHome}
                >
                  Back to Home
                </button>
              </div>

              <div className="section-header">
                <div>
                  <span className="section-kicker">Account Settings</span>
                  <h1 className="section-title">Settings for @{user.username}</h1>
                  <p className="section-desc">
                    Review your account details, security audit history, and active session.
                  </p>
                </div>
                <button
                  type="button"
                  className="btn btn-ghost"
                  onClick={() => void handleLogout()}
                  disabled={isLoggingOut}
                >
                  {isLoggingOut ? 'Signing out...' : 'Sign Out Session'}
                </button>
              </div>

              <div className="form-stack">
                <div className="glass-card">
                  <div className="settings-grid">
                    <div className="settings-card">
                      <h3 className="card-heading">Account Details</h3>
                      <div className="settings-meta-list">
                        <div><span>Username</span> <strong>@{user.username}</strong></div>
                        <div><span>Email</span> <strong>{user.email}</strong></div>
                        <div><span>Role</span> <strong>{user.role}</strong></div>
                      </div>
                    </div>

                    <div className="settings-card">
                      <h3 className="card-heading">Workspace Summary</h3>
                      <div className="settings-meta-list">
                        <div><span>Saved Links</span> <strong>{totalElements}</strong></div>
                        <div><span>Total Clicks</span> <strong>{totalClicks}</strong></div>
                        <div><span>Session Status</span> <strong>Active</strong></div>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="glass-card">
                  <h3 className="card-heading" style={{ marginBottom: 14 }}>Security & Activity Audit Log</h3>
                  <AuditPanel refreshSignal={auditRefresh} />
                </div>
              </div>
            </div>
          </section>
        </main>
      ) : (
        <main>
          <section id="overview" className="hero-section cuttly-hero-section">
            <div className="cuttly-hero-grid" aria-hidden="true" />
            <div className="cuttly-hero-glow" aria-hidden="true" />

            <div className="inner-wrap hero-centered-wrap cuttly-hero-wrap">
              <div className="hero-copy hero-copy--centered">
                <h1 className="hero-title cuttly-hero-title cuttly-hero-title--single">
                  Shorten, share, and{' '}
                  <span className="cuttly-hero-title-accent">track every link</span>
                </h1>

                <div className="cuttly-hero-card-container">
                  <div className="cuttly-hero-card cuttly-hero-card--sleek">
                    <div className="cuttly-card-head-row">
                      <span className="cuttly-card-head-title">
                        <span className="tab-icon" aria-hidden="true">🔗</span>
                        <span>Shorten a URL</span>
                      </span>
                    </div>

                    <form className="cuttly-card-form" onSubmit={handleSubmit} noValidate>
                      <label className="sr-only" htmlFor="guest-url-input">
                        Paste a long URL
                      </label>
                      <div className="cuttly-inline-bar">
                        <input
                          id="guest-url-input"
                          type="url"
                          className="cuttly-inline-input"
                          placeholder="Paste a long URL, e.g. https://example.com/shorten-it"
                          maxLength={systemInfo?.maxUrlLength}
                          value={urlInput}
                          onChange={(event) => {
                            setUrlInput(event.target.value)
                            if (errorMessage) setErrorMessage(null)
                          }}
                        />
                        <button
                          type="submit"
                          className="cuttly-inline-submit-btn"
                          disabled={isSubmitting}
                        >
                          {isSubmitting ? 'Shortening...' : 'Shorten URL'}
                        </button>
                      </div>
                    </form>

                    {errorMessage && (
                      <div className="banner-error" style={{ marginTop: 14 }} role="alert">
                        {errorMessage}
                      </div>
                    )}

                    {latestResult && (
                      <div className="cuttly-compact-result" aria-live="polite">
                        <div className="cuttly-compact-result-row">
                          <div className="cuttly-compact-result-link">
                            <span className="cuttly-result-live-dot" aria-hidden="true" />
                            <a
                              href={latestResult.shortUrl}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="short-url-anchor"
                            >
                              {latestResult.shortUrl}
                            </a>
                          </div>

                          <div className="cuttly-compact-actions">
                            <CopyButton value={latestResult.shortUrl} label="Copy link" />
                            <button
                              type="button"
                              className={`copy-btn cuttly-qr-toggle-btn ${showQr ? 'cuttly-qr-toggle-btn--active' : ''}`}
                              onClick={() => setShowQr((prev) => !prev)}
                              aria-expanded={showQr}
                            >
                              {showQr ? 'Hide QR' : 'Show QR'}
                            </button>
                          </div>
                        </div>

                        {showQr && (
                          <div className="cuttly-qr-drawer">
                            <QrCodeCard
                              url={latestResult.shortUrl}
                              shortCode={latestResult.shortCode}
                              title={latestResult.title || undefined}
                            />
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                </div>
              </div>
            </div>
          </section>

          <CuttlyLandingSections />
        </main>
      )}

      <FooterSection />
    </div>
  )
}

export default App
