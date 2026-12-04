import { useEffect, useMemo, useState } from 'react'
import {
  QR_COLOR_PRESETS,
  generateBrandedQrSvg,
  renderSvgToPngDataUrl,
  svgToDataUri,
  triggerFileDownload,
} from '../utils/qrStudio'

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

  const [fgColor, setFgColor] = useState('#0f172a')
  const [bgColor, setBgColor] = useState('#ffffff')
  const [includeLogo, setIncludeLogo] = useState(true)
  const [svgMarkup, setSvgMarkup] = useState<string | null>(null)
  const [isExportingPng, setIsExportingPng] = useState(false)
  const [hasCopied, setHasCopied] = useState(false)

  const effectiveUrl = useMemo(() => {
    if (isLoopback && useLanIp) {
      return url.replace('localhost', customIp).replace('127.0.0.1', customIp)
    }
    return url
  }, [url, isLoopback, useLanIp, customIp])

  const previewUri = useMemo(
    () => (svgMarkup ? svgToDataUri(svgMarkup) : null),
    [svgMarkup],
  )

  useEffect(() => {
    let active = true
    generateBrandedQrSvg(effectiveUrl, { fgColor, bgColor, includeLogo })
      .then((svg) => {
        if (active) {
          setSvgMarkup(svg)
        }
      })
      .catch(() => {
        if (active) {
          setSvgMarkup(null)
        }
      })

    return () => {
      active = false
    }
  }, [effectiveUrl, fgColor, bgColor, includeLogo])

  const handleDownloadPng = async () => {
    if (!svgMarkup) return
    setIsExportingPng(true)
    try {
      const pngUrl = await renderSvgToPngDataUrl(svgMarkup, effectiveUrl, {
        fgColor,
        bgColor,
        includeLogo,
      })
      triggerFileDownload(pngUrl, `tynko-qr-${shortCode || 'link'}.png`)
    } finally {
      setIsExportingPng(false)
    }
  }

  const handleDownloadSvg = () => {
    if (!svgMarkup) return
    const blob = new Blob([svgMarkup], { type: 'image/svg+xml;charset=utf-8' })
    const blobUrl = URL.createObjectURL(blob)
    triggerFileDownload(blobUrl, `tynko-qr-${shortCode || 'link'}.svg`)
    window.setTimeout(() => URL.revokeObjectURL(blobUrl), 1000)
  }

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(effectiveUrl)
      setHasCopied(true)
      window.setTimeout(() => setHasCopied(false), 2000)
    } catch {
      // Fallback ignored if clipboard blocked
    }
  }

  return (
    <div className="qr-liquid-card qr-studio-card">
      <div className="qr-card-header">
        <div className="qr-badge">Branded QR Studio</div>
        <span className="qr-meta">High-res SVG & PNG</span>
      </div>

      <div className="qr-preview-frame" style={{ background: bgColor }}>
        {previewUri ? (
          <img src={previewUri} alt={`QR Code for ${effectiveUrl}`} className="qr-image" />
        ) : (
          <div className="qr-skeleton" aria-label="Loading QR code" />
        )}
      </div>

      {/* Custom Branding Studio Controls */}
      <div className="qr-studio-controls">
        <div className="qr-studio-section">
          <span className="qr-studio-label">Color Theme</span>
          <div className="qr-preset-row" role="group" aria-label="QR color presets">
            {QR_COLOR_PRESETS.map((preset) => {
              const isSelected = fgColor === preset.fgColor && bgColor === preset.bgColor
              return (
                <button
                  key={preset.id}
                  type="button"
                  title={preset.label}
                  aria-label={`${preset.label} theme`}
                  className={`qr-preset-swatch ${isSelected ? 'qr-preset-swatch--active' : ''}`}
                  style={{
                    background: `linear-gradient(135deg, ${preset.fgColor} 55%, ${preset.bgColor} 55%)`,
                  }}
                  onClick={() => {
                    setFgColor(preset.fgColor)
                    setBgColor(preset.bgColor)
                  }}
                />
              )
            })}
          </div>
        </div>

        <div className="qr-color-pickers-row">
          <label className="qr-color-picker-item">
            <span>Dots</span>
            <input
              type="color"
              aria-label="QR dots color"
              value={fgColor}
              onChange={(event) => setFgColor(event.target.value)}
            />
          </label>
          <label className="qr-color-picker-item">
            <span>Background</span>
            <input
              type="color"
              aria-label="QR background color"
              value={bgColor}
              onChange={(event) => setBgColor(event.target.value)}
            />
          </label>
          <label className="qr-logo-toggle-chip">
            <input
              type="checkbox"
              checked={includeLogo}
              onChange={(event) => setIncludeLogo(event.target.checked)}
            />
            <span>Tynko Logo</span>
          </label>
        </div>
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
          onClick={() => void handleDownloadPng()}
          disabled={!svgMarkup || isExportingPng}
        >
          {isExportingPng ? 'Exporting...' : 'Download PNG'}
        </button>

        <button
          type="button"
          className="btn btn-secondary btn-sm"
          onClick={handleDownloadSvg}
          disabled={!svgMarkup}
        >
          Download SVG
        </button>

        <button
          type="button"
          className="btn btn-ghost btn-sm"
          onClick={() => void handleCopy()}
        >
          {hasCopied ? 'Copied' : 'Copy Link'}
        </button>
      </div>

      {title && <p className="qr-caption">{title}</p>}
    </div>
  )
}
