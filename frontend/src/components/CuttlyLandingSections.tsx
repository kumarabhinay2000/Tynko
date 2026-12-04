import { useEffect, useRef, useState } from 'react'

type FeatureTabId = 'links' | 'qr' | 'manage'

const FEATURE_TABS: { id: FeatureTabId; label: string; icon: string; index: number }[] = [
  { id: 'links', label: 'Short links', icon: '🔗', index: 0 },
  { id: 'qr', label: 'Instant QR Codes', icon: '▦', index: 1 },
  { id: 'manage', label: 'Manage your links', icon: '⚡', index: 2 },
]

const FEATURE_CARDS: {
  id: string
  tabId: FeatureTabId
  icon: string
  title: string
  text: string
  image: string
  alt: string
}[] = [
  {
    id: 'feature-card-links',
    tabId: 'links',
    icon: '🔗',
    title: 'Share links',
    text: 'Tynko lets you shorten and customize links across all social channels, mobile apps, and websites effortlessly.',
    image: '/visuals/feature-share-links.jpg',
    alt: 'Share shortened links across mobile, laptop, email, and chat',
  },
  {
    id: 'feature-card-qr',
    tabId: 'qr',
    icon: '📈',
    title: 'Drive conversions',
    text: 'Direct your visitors through fast, security-checked routes to clean destination pages with instant QR access.',
    image: '/visuals/feature-drive-conversions.jpg',
    alt: 'Fast secure link routing driving higher conversions',
  },
  {
    id: 'feature-card-manage',
    tabId: 'manage',
    icon: '📊',
    title: 'Track results',
    text: 'Use live click telemetry in your profile workspace to monitor campaign traffic and audience reach in real time.',
    image: '/visuals/feature-track-results.jpg',
    alt: 'Real-time click analytics dashboard and telemetry chart',
  },
]

const HOW_IT_WORKS_STEPS = [
  {
    step: '01',
    title: 'Paste Destination URL',
    desc: 'Enter any long web address into the shortener box. URLs are safely validated and prepared for instant compression.',
    tag: 'Fast and Simple',
    image: '/visuals/step-1-paste-url.jpg',
    alt: 'Pasting a long URL into Tynko for instant compression',
  },
  {
    step: '02',
    title: 'Customize Slug and Expiration',
    desc: 'Create an easy to remember custom path or select an expiration timer (1 hour, 24 hours, 7 days, or 30 days).',
    tag: 'Full Control',
    image: '/visuals/step-2-customize-slug.jpg',
    alt: 'Customizing a short URL slug and expiration countdown timer',
  },
  {
    step: '03',
    title: 'Get Short Link and QR Code',
    desc: 'Instantly copy your compact URL or open and download high resolution QR codes ready for mobile sharing or print.',
    tag: 'Instant Delivery',
    image: '/visuals/step-3-qr-delivery.jpg',
    alt: 'Scanning an instant Tynko QR code with a smartphone',
  },
]

export function CuttlyLandingSections() {
  const [activeFeatureTab, setActiveFeatureTab] = useState<FeatureTabId>('links')
  const trackRef = useRef<HTMLDivElement | null>(null)
  const isManualScrollRef = useRef(false)

  useEffect(() => {
    if (typeof window === 'undefined') {
      return
    }

    let rafId: number | null = null

    const updateActiveFromScroll = () => {
      rafId = null
      if (isManualScrollRef.current) {
        return
      }

      const trackEl = trackRef.current
      if (!trackEl) {
        return
      }

      const rect = trackEl.getBoundingClientRect()
      const scrollable = rect.height - window.innerHeight
      if (scrollable <= 40) {
        return
      }

      const progress = Math.min(1, Math.max(0, -rect.top / scrollable))
      if (progress < 0.34) {
        setActiveFeatureTab('links')
      } else if (progress < 0.68) {
        setActiveFeatureTab('qr')
      } else {
        setActiveFeatureTab('manage')
      }
    }

    const onScroll = () => {
      if (rafId === null) {
        rafId = window.requestAnimationFrame(updateActiveFromScroll)
      }
    }

    window.addEventListener('scroll', onScroll, { passive: true })
    window.addEventListener('resize', onScroll, { passive: true })
    return () => {
      window.removeEventListener('scroll', onScroll)
      window.removeEventListener('resize', onScroll)
      if (rafId !== null) {
        window.cancelAnimationFrame(rafId)
      }
    }
  }, [])

  const handleFeatureTabClick = (tabId: FeatureTabId, index: number) => {
    setActiveFeatureTab(tabId)
    const trackEl = trackRef.current
    if (!trackEl || typeof window === 'undefined') {
      return
    }

    const rect = trackEl.getBoundingClientRect()
    const scrollable = rect.height - window.innerHeight
    if (scrollable <= 40) {
      return
    }

    const targetFractions = [0.05, 0.5, 0.92]
    const trackTop = rect.top + window.scrollY
    const targetScrollY = trackTop + scrollable * targetFractions[index]

    isManualScrollRef.current = true
    window.scrollTo({ top: targetScrollY, behavior: 'smooth' })
    window.setTimeout(() => {
      isManualScrollRef.current = false
    }, 650)
  }

  return (
    <div className="cuttly-sections">
      {/* 1. How Tynko Works (3-Step Guide with Visuals) */}
      <section className="cuttly-how-it-works inner-wrap">
        <div className="cuttly-feature-header">
          <h2 className="cuttly-section-title">How Tynko Works</h2>
        </div>

        <div className="steps-grid">
          {HOW_IT_WORKS_STEPS.map((item) => (
            <div key={item.step} className="step-card glass-card">
              <div className="step-number-wrap">
                <span className="step-number">{item.step}</span>
                <span className="step-tag">{item.tag}</span>
              </div>
              <div className="step-visual-frame">
                <img
                  src={item.image}
                  alt={item.alt}
                  className="step-visual-img"
                  loading="lazy"
                />
              </div>
              <h3 className="step-title">{item.title}</h3>
              <p className="step-desc">{item.desc}</p>
            </div>
          ))}
        </div>
      </section>

      {/* 2. Explore Features Section (Pinned Left Crossfading Card + Right Mid-Centered Copy) */}
      <section className="cuttly-feature-section inner-wrap">
        <div ref={trackRef} className="cuttly-scroll-track">
          <div className="cuttly-sticky-showcase cuttly-sticky-viewport">
            {/* Left Column: Single Pinned Card Stage that slowly crossfades on scroll */}
            <div className="cuttly-scrolling-cards cuttly-pinned-stage">
              {FEATURE_CARDS.map((card) => {
                const isActive = activeFeatureTab === card.tabId
                return (
                  <article
                    key={card.id}
                    id={card.id}
                    aria-hidden={!isActive}
                    className={`cuttly-scroll-card cuttly-pinned-card ${isActive ? 'cuttly-pinned-card--active' : 'cuttly-pinned-card--inactive'}`}
                  >
                    <div className="cuttly-scroll-card-media">
                      <img
                        src={card.image}
                        alt={card.alt}
                        className="cuttly-scroll-card-img"
                        loading="lazy"
                      />
                    </div>
                    <div className="cuttly-scroll-card-body">
                      <div className="cuttly-scroll-card-head">
                        <span className="cuttly-pillar-icon">{card.icon}</span>
                        <h4 className="cuttly-pillar-title">{card.title}</h4>
                      </div>
                      <p className="cuttly-pillar-text">{card.text}</p>
                    </div>
                  </article>
                )
              })}
            </div>

            {/* Right Column: Vertically Centered Heading & Single-Row Pills */}
            <div className="cuttly-sticky-panel cuttly-sticky-panel--mid">
              <h2 className="cuttly-section-title cuttly-sticky-title">
                Everything You Need to Share Smarter
              </h2>
              <p className="cuttly-section-sub cuttly-sticky-sub">
                Explore features for more <span className="cuttly-emoji-accent">⚡</span> efficiency. Use Tynko to save your hours of work.
              </p>

              <div className="cuttly-tab-switchers cuttly-tab-switchers--sticky">
                {FEATURE_TABS.map((tab) => (
                  <button
                    key={tab.id}
                    type="button"
                    className={`cuttly-tab-btn ${activeFeatureTab === tab.id ? 'cuttly-tab-btn--active' : ''}`}
                    onClick={() => handleFeatureTabClick(tab.id, tab.index)}
                  >
                    <span>{tab.icon}</span>
                    <span>{tab.label}</span>
                  </button>
                ))}
              </div>
            </div>
          </div>
        </div>
      </section>
    </div>
  )
}
