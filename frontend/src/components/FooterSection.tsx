interface FooterSectionProps {
  serviceName?: string
  currentHost?: string
}

export function FooterSection({
  serviceName = 'url-shorter-backend',
  currentHost = '',
}: FooterSectionProps) {
  return (
    <footer className="site-footer">
      <div className="inner-wrap footer-inner-grid">
        {/* Brand Column */}
        <div className="footer-brand-col">
          <div className="brand-link">
            <span className="brand-mark tynko-brand-mark">
              <img src="/tynko-icon.svg" alt="Tynko" className="tynko-nav-icon" width="28" height="28" />
            </span>
            <span className="brand-name-bold">Tynko</span>
          </div>

          <p className="footer-brand-desc">
            High performance URL shortening, custom branded links, instant downloadable QR codes, and click analytics designed for speed and security.
          </p>

          <div className="footer-system-status">
            <span className="status-dot-pulse" aria-hidden="true" />
            <span>Service {serviceName} active</span>
          </div>
        </div>

        {/* Product Column */}
        <div className="footer-col">
          <h4 className="footer-col-title">Shortener</h4>
          <ul className="footer-link-list">
            <li><a href="#workspace">Shorten Link</a></li>
            <li><a href="#workspace">Instant QR Code</a></li>
            <li><a href="#features">Custom Slugs</a></li>
            <li><a href="#features">Auto-Expiration</a></li>
          </ul>
        </div>

        {/* How It Works Column */}
        <div className="footer-col">
          <h4 className="footer-col-title">Platform</h4>
          <ul className="footer-link-list">
            <li><a href="#features">How It Works</a></li>
            <li><a href="#features">AI Tagging</a></li>
            <li><a href="#workspace">Live Click Tracker</a></li>
            <li><a href="#workspace">Audit Vault</a></li>
          </ul>
        </div>

        {/* Developer Column */}
        <div className="footer-col">
          <h4 className="footer-col-title">Developers</h4>
          <ul className="footer-link-list">
            <li>
              <a href="/swagger-ui.html" target="_blank" rel="noopener noreferrer">
                Swagger API Docs
              </a>
            </li>
            <li>
              <a href="/actuator/health" target="_blank" rel="noopener noreferrer">
                System Health Probe
              </a>
            </li>
            <li>
              <a href="/actuator/prometheus" target="_blank" rel="noopener noreferrer">
                Prometheus Metrics
              </a>
            </li>
          </ul>
        </div>
      </div>

      <div className="footer-bottom-bar">
        <div className="inner-wrap footer-bottom-inner">
          <div className="footer-copy">
            (c) 2026 Tynko. High performance URL router and QR studio.
          </div>
          <div className="footer-meta-host">
            Connected host: {currentHost || 'localhost'}
          </div>
        </div>
      </div>
    </footer>
  )
}
