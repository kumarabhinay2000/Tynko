import { useCallback, useEffect, useMemo, useRef, useState, type SubmitEvent } from 'react'
import {
  analyzeUrl,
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
import { useReveal } from './hooks/useReveal'
import { useTheme } from './hooks/useTheme'
import type {
  LinkAnalysisResponse,
  ShortUrlResponse,
  SystemInfoResponse,
  UserProfile,
} from './types/url'
import './App.css'

type WorkspaceTab = 'recent' | 'rag' | 'chat' | 'audit'
type ExpiryOption = 'never' | '1h' | '24h' | '7d' | '30d'

const PAGE_SIZE = 10

function computeExpiresAt(option: ExpiryOption): string | null {
  const hoursMap: Record<Exclude<ExpiryOption, 'never'>, number> = {
    '1h': 1,
    '24h': 24,
    '7d': 24 * 7,
    '30d': 24 * 30,
  }
  if (option === 'never') {
    return null
  }
  return new Date(Date.now() + hoursMap[option] * 60 * 60 * 1000).toISOString()
}

export function App() {
  const { theme, toggleTheme } = useTheme()
  const [user, setUser] = useState<UserProfile | null>(null)
  const [currentView, setCurrentView] = useState<'home' | 'auth'>(() => {
    if (typeof window !== 'undefined') {
      const hash = window.location.hash.toLowerCase()
      if (hash === '#login' || hash === '#register' || hash === '#auth') {
        return 'auth'
      }
    }
    return 'home'
  })
  const [authMode, setAuthMode] = useState<'login' | 'register'>('login')
  const [authNotice, setAuthNotice] = useState<string | null>(null)
  const [isCheckingAuth, setIsCheckingAuth] = useState(() => Boolean(getStoredToken()))

  const [systemInfo, setSystemInfo] = useState<SystemInfoResponse | null>(null)

  const [urlInput, setUrlInput] = useState('')
  const [customSlug, setCustomSlug] = useState('')
  const [expiryOption, setExpiryOption] = useState<ExpiryOption>('never')
  const [enrichWithAi, setEnrichWithAi] = useState(true)
  const [latestResult, setLatestResult] = useState<ShortUrlResponse | null>(null)
  const [analysis, setAnalysis] = useState<LinkAnalysisResponse | null>(null)

  const [recentUrls, setRecentUrls] = useState<ShortUrlResponse[]>([])
  const [searchInput, setSearchInput] = useState('')
  const [appliedQuery, setAppliedQuery] = useState('')
  const queryRef = useRef('')
  const [page, setPage] = useState(0)
  const pageRef = useRef(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  const [activeTab, setActiveTab] = useState<WorkspaceTab>('recent')
  const [auditRefresh, setAuditRefresh] = useState(0)
  const [isLoadingList, setIsLoadingList] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isAnalyzing, setIsAnalyzing] = useState(false)
  const [isLoggingOut, setIsLoggingOut] = useState(false)
  const [deletingCode, setDeletingCode] = useState<string | null>(null)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const workspaceReveal = useReveal<HTMLElement>()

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
      } else if (
        hash === '#overview' ||
        hash === '#workspace' ||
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
        window.location.hash === '#auth'
      ) {
        window.history.replaceState(null, '', window.location.pathname)
      }
      window.scrollTo({ top: 0, behavior: 'smooth' })
    }
  }

  const handleLogout = async () => {
    setIsLoggingOut(true)
    await logoutUser()
    setUser(null)
    setRecentUrls([])
    setSearchInput('')
    setAppliedQuery('')
    queryRef.current = ''
    setLatestResult(null)
    setAnalysis(null)
    setTotalElements(0)
    setTotalPages(0)
    setErrorMessage(null)
    setAuthNotice('Signed out cleanly and revoked active session token.')
    setIsLoggingOut(false)
  }

  const handleAnalyze = async () => {
    if (!user) {
      navigateToAuth('login', 'Sign in to preview link safety and suggested custom slugs.')
      return
    }
    const trimmed = urlInput.trim()
    if (!trimmed) {
      setErrorMessage('Enter a valid URL first to inspect AI link suggestions.')
      return
    }

    setErrorMessage(null)
    setIsAnalyzing(true)
    try {
      const result = await analyzeUrl(trimmed)
      setAnalysis(result)
      if (!customSlug.trim() && result.suggestedSlugs.length > 0) {
        setCustomSlug(result.suggestedSlugs[0])
      }
      setAuditRefresh((n) => n + 1)
    } catch (error) {
      if (!getStoredToken()) {
        setUser(null)
      }
      setErrorMessage(error instanceof Error ? error.message : 'Unable to analyze this URL.')
    } finally {
      setIsAnalyzing(false)
    }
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
      const expiresAt = computeExpiresAt(expiryOption)
      const created = await createShortUrl(trimmed, customSlug, enrichWithAi, expiresAt)
      setLatestResult(created)
      setUrlInput('')
      setCustomSlug('')
      setExpiryOption('never')
      setAnalysis(null)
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
  const currentHost = typeof window !== 'undefined' ? window.location.origin : ''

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
                  window.history.replaceState(null, '', window.location.pathname + '#workspace')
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
          <a href="#overview" className="brand-link">
            <span className="brand-mark tynko-brand-mark">
              <img src="/tynko-icon.svg" alt="Tynko" className="tynko-nav-icon" width="28" height="28" />
            </span>
            <span className="brand-name-bold">Tynko</span>
          </a>

          <div className="header-actions">
            <ThemeToggle theme={theme} onToggle={toggleTheme} />
            {isCheckingAuth ? (
              <span className="skeleton-line" aria-hidden="true" />
            ) : user ? (
              <>
                <span className="user-badge">@{user.username}</span>
                <button
                  type="button"
                  className="btn btn-ghost"
                  onClick={() => void handleLogout()}
                  disabled={isLoggingOut}
                >
                  {isLoggingOut ? 'Signing out...' : 'Log Out'}
                </button>
              </>
            ) : (
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => navigateToAuth('login')}
              >
                Sign In
              </button>
            )}
          </div>
        </div>
      </header>

      <main>
        <section id="overview" className="hero-section cuttly-hero-section">
          <div className="cuttly-hero-glow" aria-hidden="true" />

          <div className="inner-wrap hero-centered-wrap cuttly-hero-wrap">
            <div className="hero-copy hero-copy--centered">
              <h1 className="hero-title cuttly-hero-title">
                Make every connection count
              </h1>

              <p className="hero-subtitle cuttly-hero-subtitle">
                Create short links, QR Codes, share them anywhere. Track what is working,
                and what is not. All inside the Tynko Connection Platform.
              </p>

              <div className="cuttly-hero-card-container">
                <div className="cuttly-hero-card">
                  {/* Top Segmented Tabs inside the Card */}
                  <div className="cuttly-card-tabs" role="tablist">
                    <button
                      type="button"
                      className="cuttly-card-tab cuttly-card-tab--active"
                      role="tab"
                      aria-selected="true"
                    >
                      <span className="tab-icon">🔗</span>
                      <span className="tab-title">Shorten a URL</span>
                    </button>
                    <button
                      type="button"
                      className="cuttly-card-tab"
                      role="tab"
                      aria-selected="false"
                      onClick={() => {
                        const el = document.getElementById('guest-url-input')
                        el?.focus()
                      }}
                    >
                      <span className="tab-icon">▦</span>
                      <span className="tab-title">QR code</span>
                    </button>
                    <button
                      type="button"
                      className="cuttly-card-tab"
                      role="tab"
                      aria-selected="false"
                      onClick={() => {
                        const el = document.getElementById('guest-slug-input')
                        el?.focus()
                      }}
                    >
                      <span className="tab-icon">📱</span>
                      <span className="tab-title">Link in bio</span>
                    </button>
                  </div>

                  <form className="cuttly-card-form" onSubmit={handleSubmit} noValidate>
                    {/* Field 1: Paste a long URL */}
                    <div className="cuttly-field-group">
                      <label className="cuttly-field-label" htmlFor="guest-url-input">
                        Paste a long URL
                      </label>
                      <input
                        id="guest-url-input"
                        type="url"
                        className="cuttly-text-input"
                        placeholder="Example: https://super-long-link.com/shorten-it"
                        maxLength={systemInfo?.maxUrlLength}
                        value={urlInput}
                        onChange={(event) => {
                          setUrlInput(event.target.value)
                          if (errorMessage) setErrorMessage(null)
                        }}
                      />
                    </div>

                    {/* Field 2: Domain and Alias Row */}
                    <div className="cuttly-dual-row">
                      <div className="cuttly-field-group cuttly-domain-cell">
                        <label className="cuttly-field-label" htmlFor="cuttly-domain-display">
                          Domain
                        </label>
                        <div className="cuttly-domain-box" id="cuttly-domain-display">
                          <span className="cuttly-domain-text">tynko.link</span>
                          <span className="cuttly-lock-icon" aria-hidden="true">🔒</span>
                        </div>
                      </div>

                      <div className="cuttly-field-group cuttly-alias-cell">
                        <label className="cuttly-field-label" htmlFor="guest-slug-input">
                          Enter alias/slug
                        </label>
                        <div className="cuttly-slug-box">
                          <span className="cuttly-slash-prefix">/</span>
                          <input
                            id="guest-slug-input"
                            type="text"
                            className="cuttly-slug-input"
                            placeholder="example-favourite-link"
                            maxLength={systemInfo?.slugMaxLength}
                            value={customSlug}
                            onChange={(event) => setCustomSlug(event.target.value)}
                          />
                        </div>
                      </div>
                    </div>

                    {/* Expiration duration & legal disclaimer */}
                    <div className="cuttly-options-row">
                      <div className="cuttly-expiry-wrap">
                        <label className="cuttly-field-label" htmlFor="guest-expiry-select">
                          Expiration duration
                        </label>
                        <select
                          id="guest-expiry-select"
                          className="cuttly-select"
                          value={expiryOption}
                          onChange={(event) => setExpiryOption(event.target.value as ExpiryOption)}
                        >
                          <option value="never">Never expires</option>
                          <option value="1h">1 Hour</option>
                          <option value="24h">24 Hours</option>
                          <option value="7d">7 Days</option>
                          <option value="30d">30 Days</option>
                        </select>
                      </div>

                      <p className="cuttly-terms-notice">
                        By clicking Shorten URL, you agree to Tynko Terms of Service, Privacy Policy and Cookie Policy.
                      </p>
                    </div>

                    {user && (
                      <div className="cuttly-auth-user-bar" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8, margin: '6px 0 10px' }}>
                        <label className="checkbox-toggle" style={{ fontSize: '0.84rem' }}>
                          <input
                            type="checkbox"
                            checked={enrichWithAi}
                            onChange={(event) => setEnrichWithAi(event.target.checked)}
                            disabled={isSubmitting}
                          />
                          <span>Extract metadata and index destination for semantic search</span>
                        </label>

                        <button
                          type="button"
                          className="btn btn-ghost"
                          style={{ fontSize: '0.82rem', padding: '4px 10px' }}
                          onClick={() => void handleAnalyze()}
                          disabled={isSubmitting || isAnalyzing}
                        >
                          {isAnalyzing ? 'Analyzing...' : 'Suggest Metadata'}
                        </button>
                      </div>
                    )}

                    {analysis && (
                      <div className="result-panel" style={{ borderColor: 'rgba(99, 102, 241, 0.35)', background: 'rgba(99, 102, 241, 0.08)', margin: '10px 0' }}>
                        <div className="result-top">
                          <div>
                            <span className="section-kicker">Link Preview</span>
                            <h3 className="card-heading">{analysis.title}</h3>
                          </div>
                          <div className="link-item-actions">
                            <span className="pill">{analysis.category}</span>
                            <span
                              className={`pill ${analysis.safetyStatus === 'SAFE' ? 'pill--safe' : 'pill--caution'}`}
                              title={analysis.safetyReason}
                            >
                              {analysis.safetyStatus}
                            </span>
                          </div>
                        </div>
                        <p className="item-summary" style={{ marginBottom: 8 }}>{analysis.summary}</p>
                        {analysis.suggestedSlugs.length > 0 && (
                          <div className="chip-row" style={{ marginBottom: 0 }}>
                            {analysis.suggestedSlugs.map((slug) => (
                              <button
                                key={slug}
                                type="button"
                                className={`chip-btn ${customSlug === slug ? 'chip-btn--active' : ''}`}
                                onClick={() => setCustomSlug(slug)}
                              >
                                /{slug}
                              </button>
                            ))}
                          </div>
                        )}
                      </div>
                    )}

                    {/* Big Full-Width Blue Button */}
                    <button
                      type="submit"
                      className="cuttly-primary-submit-btn"
                      disabled={isSubmitting || isAnalyzing}
                    >
                      {isSubmitting ? 'Shortening...' : 'Shorten URL'}
                    </button>
                  </form>

                  {errorMessage && (
                    <div className="banner-error" style={{ marginTop: 14 }} role="alert">
                      {errorMessage}
                    </div>
                  )}

                  {latestResult && (
                    <div className="shorten-output-grid cuttly-result-panel">
                      <div className="result-panel" aria-live="polite">
                        <div className="result-top">
                          <span className="section-kicker">Short link created</span>
                          <div className="link-item-actions">
                            <span className="clicks-badge">/{latestResult.shortCode}</span>
                          </div>
                        </div>
                        <div className="result-main">
                          <a
                            href={latestResult.shortUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="short-url-anchor"
                          >
                            {latestResult.shortUrl}
                          </a>
                          <CopyButton value={latestResult.shortUrl} label="Copy link" />
                        </div>
                        <div className="link-item-bottom">
                          <span className="item-original-url" title={latestResult.originalUrl}>
                            Destination: {latestResult.originalUrl}
                          </span>
                        </div>
                      </div>

                      <QrCodeCard
                        url={latestResult.shortUrl}
                        shortCode={latestResult.shortCode}
                        title={latestResult.title || undefined}
                      />
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </section>

        {user && (
          <section
            id="workspace"
            ref={workspaceReveal.ref}
            className={`section-block reveal-block ${workspaceReveal.isVisible ? 'is-visible' : ''}`}
          >
            <div className="inner-wrap">
              <div className="section-header">
                <div>
                  <span className="section-kicker">Interactive Workspace</span>
                  <h2 className="section-title">
                    Saved links, search, and audit for @{user.username} ({totalClicks} total clicks)
                  </h2>
                  <p className="section-desc">
                    Manage your saved routes, semantic embeddings search, and security audit logs.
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

              <div className="glass-card">
                <div className="segmented-tabs" role="tablist" aria-label="Workspace panels">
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
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'audit'}
                    className={`seg-btn ${activeTab === 'audit' ? 'seg-btn--active' : ''}`}
                    onClick={() => setActiveTab('audit')}
                  >
                    Audit Log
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
                          : 'No short links created yet. Enter a URL above to store and index your first link.'}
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

                {activeTab === 'audit' && <AuditPanel refreshSignal={auditRefresh} />}
              </div>
            </div>
          </section>
        )}

        <CuttlyLandingSections
          systemInfo={systemInfo}
          aiStatus={aiStatus}
          onTryShortener={() => {
            const el = document.getElementById('guest-url-input')
            el?.focus()
            el?.scrollIntoView({ behavior: 'smooth' })
          }}
        />
      </main>

      <FooterSection
        serviceName={systemInfo?.serviceName}
        currentHost={currentHost}
      />
    </div>
  )
}

export default App
