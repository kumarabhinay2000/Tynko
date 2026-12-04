export function FooterSection() {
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
            Fast link shortening, instant QR codes, and real-time click analytics built for clean sharing.
          </p>
        </div>

        {/* Shortener Column */}
        <div className="footer-col">
          <h4 className="footer-col-title">Shortener</h4>
          <ul className="footer-link-list">
            <li><a href="#overview">Shorten Link</a></li>
            <li><a href="#overview">Instant QR Code</a></li>
            <li><a href="#profile">My Profile</a></li>
          </ul>
        </div>

        {/* Platform Column */}
        <div className="footer-col">
          <h4 className="footer-col-title">Platform</h4>
          <ul className="footer-link-list">
            <li><a href="#overview">How It Works</a></li>
            <li><a href="#profile">Live Click Tracker</a></li>
            <li><a href="#profile">AI Link Search</a></li>
          </ul>
        </div>
      </div>
    </footer>
  )
}
