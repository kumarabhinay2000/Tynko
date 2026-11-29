import { useEffect, useMemo, useState } from 'react'
import QRCode from 'qrcode'

interface QrCodeCardProps {
  url: string
  title?: string
  shortCode?: string
}

export function QrCodeCard({ url, title, shortCode }: QrCodeCardProps) {
  const isLoopback = url.includes('localhost') || url.includes('127.0.0.1')
  const detectedLanIp = '192.168.1.37'

  const [useLanIp, setUseLanIp] = useState(isLoopback)
  const [customIp, setCustomIp] = useState(detectedLanIp)
  const [isEditingIp, setIsEditingIp] = useState(false)
  const [dataUrl, setDataUrl] = useState<string | null>(null)
  const [hasCopied, setHasCopied] = useState(false)

  const effectiveUrl = useMemo(() => {
    if (isLoopback && useLanIp) {
      return url.replace('localhost', customIp).replace('127.0.0.1', customIp)
    }
    return url
  }, [url, isLoopback, useLanIp, customIp])

  useEffect(() => {
    let active = true
    QRCode.toDataURL(effectiveUrl, {
      width: 260,
      margin: 2,
      color: {
        dark: '#0f172a',
        light: '#ffffff',
      },
      errorCorrectionLevel: 'M',
    })
      .then((generatedUrl) => {
        if (active) {
          setDataUrl(generatedUrl)
        }
      })
      .catch(() => {
        if (active) {
          setDataUrl(null)
        }
      })

    return () => {
      active = false
    }
  }, [effectiveUrl])

  const handleDownload = () => {
    if (!dataUrl) return
    const link = document.createElement('a')
    link.href = dataUrl
    link.download = `qr-${shortCode || 'link'}.png`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
  }

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(effectiveUrl)
      setHasCopied(true)
      setTimeout(() => setHasCopied(false), 2000)
    } catch {
      // Fallback
    }
  }

  return (
    <div className="qr-liquid-card">
      <div className="qr-card-header">
        <div className="qr-badge">Instant QR Code</div>
        <span className="qr-meta">Scan to open on mobile</span>
      </div>

      <div className="qr-preview-frame">
        {dataUrl ? (
          <img src={dataUrl} alt={`QR Code for ${effectiveUrl}`} className="qr-image" />
        ) : (
          <div className="qr-skeleton" aria-label="Loading QR code" />
        )}
      </div>

      {isLoopback && (
        <div className="qr-network-selector">
          <div className="qr-network-toggle-row">
            <button
              type="button"
              className={`qr-net-btn ${useLanIp ? 'qr-net-btn--active' : ''}`}
              onClick={() => setUseLanIp(true)}
            >
              Phone Wi-Fi ({customIp})
            </button>
            <button
              type="button"
              className={`qr-net-btn ${!useLanIp ? 'qr-net-btn--active' : ''}`}
              onClick={() => setUseLanIp(false)}
            >
              PC Localhost
            </button>
          </div>

          <div className="qr-net-hint">
            <span>Scan with phone on same Wi-Fi</span>
            <button
              type="button"
              className="qr-ip-edit-btn"
              onClick={() => setIsEditingIp((prev) => !prev)}
            >
              {isEditingIp ? 'Save' : 'Change IP'}
            </button>
          </div>

          {isEditingIp && (
            <div className="qr-ip-input-wrap">
              <input
                id="qr-ip-field"
                type="text"
                className="qr-ip-input"
                value={customIp}
                onChange={(e) => setCustomIp(e.target.value.trim())}
                placeholder="192.168.1.37"
              />
            </div>
          )}
        </div>
      )}

      <div className="qr-url-display">
        <span className="qr-url-text">{effectiveUrl}</span>
      </div>

      <div className="qr-actions-row">
        <button
          type="button"
          className="btn btn-primary btn-sm"
          onClick={handleDownload}
          disabled={!dataUrl}
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
            <path strokeLinecap="round" strokeLinejoin="round" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2" />
            <path strokeLinecap="round" strokeLinejoin="round" d="M7 10l5 5 5-5" />
            <path strokeLinecap="round" strokeLinejoin="round" d="M12 15V3" />
          </svg>
          Download QR
        </button>

        <button
          type="button"
          className="btn btn-secondary btn-sm"
          onClick={() => void handleCopy()}
        >
          {hasCopied ? 'Copied' : 'Copy Link'}
        </button>
      </div>

      {title && <p className="qr-caption">{title}</p>}
    </div>
  )
}
