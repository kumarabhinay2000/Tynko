interface UserExperienceSectionProps {
  onTryShortener: () => void
}

export function UserExperienceSection({ onTryShortener }: UserExperienceSectionProps) {
  const steps = [
    {
      step: '01',
      title: 'Paste Destination URL',
      desc: 'Enter any long web address into the shortener box. URLs are safely validated and prepared for instant compression.',
      tag: 'Fast and Simple',
    },
    {
      step: '02',
      title: 'Customize Slug and Expiration',
      desc: 'Create an easy to remember custom path or select an expiration timer (1 hour, 24 hours, 7 days, or 30 days).',
      tag: 'Full Control',
    },
    {
      step: '03',
      title: 'Get Short Link and QR Code',
      desc: 'Instantly copy your compact URL or download the high-resolution QR code ready for mobile sharing or print.',
      tag: 'Instant Delivery',
    },
  ]

  const features = [
    {
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" d="M12 4v1m6 11h2m-6 0h-2v4m0-11v3m0 0h.01M12 12h4.01M16 20h4M4 12h4m12 0h.01M5 8h2a1 1 0 001-1V5a1 1 0 00-1-1H5a1 1 0 00-1 1v2a1 1 0 001 1zm12 0h2a1 1 0 001-1V5a1 1 0 00-1-1h-2a1 1 0 00-1 1v2a1 1 0 001 1zM5 20h2a1 1 0 001-1v-2a1 1 0 00-1-1H5a1 1 0 00-1 1v2a1 1 0 001 1z" />
        </svg>
      ),
      title: 'Instant QR Codes',
      text: 'Every shortened URL automatically generates a crisp, high-resolution QR code that you can download and print immediately.',
      badge: 'Auto Generated',
    },
    {
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" d="M9.663 17h4.673M12 3v1m6.364 1.636l-.707.707M21 12h-1M4 12H3m3.343-5.657l-.707-.707m2.828 9.9a5 5 0 117.072 0l-.548.547A3.374 3.374 0 0014 18.469V19a2 2 0 11-4 0v-.531c0-.895-.356-1.754-.988-2.386l-.548-.547z" />
        </svg>
      ),
      title: 'Smart AI Summaries',
      text: 'Optionally let AI analyze destination pages to produce concise summaries, relevant search tags, and clean metadata.',
      badge: 'AI Powered',
    },
    {
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" d="M13.828 10.172a4 4 0 00-5.656 0l-4 4a4 4 0 105.656 5.656l1.102-1.101m-.758-4.899a4 4 0 005.656 0l4-4a4 4 0 00-5.656-5.656l-1.1 1.1" />
        </svg>
      ),
      title: 'Custom Branded Slugs',
      text: 'Replace obscure random numbers with readable, branded short URLs like /launch or /portfolio that boost clicks.',
      badge: 'Brand Identity',
    },
    {
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
        </svg>
      ),
      title: 'Self-Expiring Links',
      text: 'Set links to automatically deactivate after a chosen duration to protect sensitive promotions or time-sensitive files.',
      badge: 'Privacy Guard',
    },
    {
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z" />
        </svg>
      ),
      title: 'Real-Time Click Insights',
      text: 'Monitor accurate click counts and destination reach in real time without tracking scripts or cookies.',
      badge: 'Live Analytics',
    },
    {
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z" />
        </svg>
      ),
      title: 'Private Owner Vault',
      text: 'Create a free workspace with email verification to save links, edit destinations, and revoke paths anytime.',
      badge: 'Secure Access',
    },
  ]

  return (
    <div className="user-guide-section">
      {/* Part 1: How It Works */}
      <div className="section-header center-header">
        <span className="section-kicker">Simple 3-Step Process</span>
        <h2 className="section-title">How Tynko Works</h2>
        <p className="section-desc">
          Transform long, cumbersome web addresses into fast, secure short paths and QR codes in seconds with Tynko.
        </p>
      </div>

      <div className="steps-grid">
        {steps.map((item) => (
          <div key={item.step} className="step-card glass-card">
            <div className="step-number-wrap">
              <span className="step-number">{item.step}</span>
              <span className="step-tag">{item.tag}</span>
            </div>
            <h3 className="step-title">{item.title}</h3>
            <p className="step-desc">{item.desc}</p>
          </div>
        ))}
      </div>

      {/* Part 2: Core Platform Features */}
      <div className="section-header center-header" style={{ marginTop: 72 }}>
        <span className="section-kicker">Built for Speed and Reach</span>
        <h2 className="section-title">Everything You Need to Share Smarter</h2>
        <p className="section-desc">
          Professional grade link shortening, QR generation, and analytics packed in a liquid glass interface.
        </p>
      </div>

      <div className="features-grid">
        {features.map((item) => (
          <div key={item.title} className="feature-card glass-card">
            <div className="feature-header-row">
              <div className="feature-icon-frame">{item.icon}</div>
              <span className="feature-badge">{item.badge}</span>
            </div>
            <h3 className="feature-title">{item.title}</h3>
            <p className="feature-text">{item.text}</p>
          </div>
        ))}
      </div>

      <div className="guide-cta-banner glass-card">
        <div>
          <h3 className="guide-cta-title">Ready to shorten your first link?</h3>
          <p className="guide-cta-sub">
            Generate your short URL and download your high-resolution QR code instantly.
          </p>
        </div>
        <button
          type="button"
          className="btn btn-primary"
          onClick={onTryShortener}
        >
          Open Shortener Box
        </button>
      </div>
    </div>
  )
}
