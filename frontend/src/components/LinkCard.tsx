import { useState, type SubmitEvent } from 'react'
import QRCode from 'qrcode'
import { fetchShortUrlDetails } from '../api/urlApi'
import type { ShortUrlResponse } from '../types/url'
import { CopyButton } from './CopyButton'

export type LinkEditExpiryOption = 'keep' | 'never' | '1h' | '24h' | '7d' | '30d'

export interface LinkUpdatePayload {
  originalUrl?: string
  expiresAt?: string | null
  clearExpiration?: boolean
}

interface LinkCardProps {
  item: ShortUrlResponse
  onDelete?: (shortCode: string) => void
  onUpdate?: (shortCode: string, payload: LinkUpdatePayload) => Promise<void>
  onRefreshed?: (updated: ShortUrlResponse) => void
  isDeleting?: boolean
}

function formatTimestamp(isoString: string): string {
  const date = new Date(isoString)
  if (Number.isNaN(date.getTime())) {
    return ''
  }
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

function resolveUpdatedExpiry(option: LinkEditExpiryOption): {
  expiresAt?: string | null
  clearExpiration?: boolean
} {
  if (option === 'keep') {
    return {}
  }
  if (option === 'never') {
    return { clearExpiration: true }
  }
  const hoursMap: Record<Exclude<LinkEditExpiryOption, 'keep' | 'never'>, number> = {
    '1h': 1,
    '24h': 24,
    '7d': 24 * 7,
    '30d': 24 * 30,
  }
  return {
    expiresAt: new Date(Date.now() + hoursMap[option] * 60 * 60 * 1000).toISOString(),
  }
}

export function LinkCard({
  item,
  onDelete,
  onUpdate,
  onRefreshed,
  isDeleting = false,
}: LinkCardProps) {
  const [qrDataUrl, setQrDataUrl] = useState<string | null>(null)
  const [showQr, setShowQr] = useState(false)
  const [showDetails, setShowDetails] = useState(false)
  const [detailData, setDetailData] = useState<ShortUrlResponse | null>(null)
  const [isLoadingDetails, setIsLoadingDetails] = useState(false)
  const [detailError, setDetailError] = useState<string | null>(null)
  const [isEditing, setIsEditing] = useState(false)
  const [editUrl, setEditUrl] = useState(item.originalUrl)
  const [editExpiry, setEditExpiry] = useState<LinkEditExpiryOption>('keep')
  const [editError, setEditError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  const handleToggleDetails = async () => {
    if (showDetails) {
      setShowDetails(false)
      return
    }
    setShowDetails(true)
    setDetailError(null)
    setIsLoadingDetails(true)
    try {
      const fresh = await fetchShortUrlDetails(item.shortCode)
      setDetailData(fresh)
      onRefreshed?.(fresh)
    } catch (err) {
      setDetailError(err instanceof Error ? err.message : 'Could not refresh link details.')
    } finally {
      setIsLoadingDetails(false)
    }
  }

  const handleToggleQr = async () => {
    if (showQr) {
      setShowQr(false)
      return
    }
    try {
      const dataUrl = await QRCode.toDataURL(item.shortUrl, {
        width: 240,
        margin: 2,
        color: { dark: '#0f172a', light: '#f8fafc' },
      })
      setQrDataUrl(dataUrl)
      setShowQr(true)
    } catch {
      setShowQr(false)
    }
  }

  const handleSaveEdit = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!onUpdate) {
      return
    }
    const trimmedUrl = editUrl.trim()
    if (!trimmedUrl) {
      setEditError('Destination URL cannot be empty.')
      return
    }

    setEditError(null)
    setIsSaving(true)
    try {
      const expiryPatch = resolveUpdatedExpiry(editExpiry)
      await onUpdate(item.shortCode, {
        originalUrl: trimmedUrl,
        ...expiryPatch,
      })
      setIsEditing(false)
    } catch (err) {
      setEditError(err instanceof Error ? err.message : 'Unable to save link changes.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <li className="link-item">
      <div className="link-item-top">
        <a
          href={item.shortUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="item-short-url"
        >
          {item.shortUrl}
        </a>
        <div className="link-item-actions">
          {item.expired && <span className="pill pill--danger">Expired</span>}
          {!item.expired && item.expiresAt && (
            <span className="pill" title={`Expires ${item.expiresAt}`}>
              Expires {formatTimestamp(item.expiresAt)}
            </span>
          )}
          {item.ragIndexed && <span className="pill pill--rag">Indexed</span>}
          {item.category && <span className="pill">{item.category}</span>}
          {item.safetyStatus && item.safetyStatus !== 'UNKNOWN' && (
            <span
              className={`pill ${
                item.safetyStatus === 'SAFE' ? 'pill--safe' : 'pill--caution'
              }`}
            >
              {item.safetyStatus}
            </span>
          )}
          <span className="clicks-badge">
            {item.clickCount} {item.clickCount === 1 ? 'click' : 'clicks'}
          </span>
          <CopyButton value={item.shortUrl} />
          {onRefreshed && (
            <button
              type="button"
              className={`chip-btn ${showDetails ? 'chip-btn--active' : ''}`}
              onClick={() => void handleToggleDetails()}
            >
              {showDetails ? 'Hide Details' : 'Details'}
            </button>
          )}
          <button
            type="button"
            className={`chip-btn ${showQr ? 'chip-btn--active' : ''}`}
            onClick={() => void handleToggleQr()}
          >
            {showQr ? 'Hide QR' : 'QR'}
          </button>
          {onUpdate && (
            <button
              type="button"
              className={`chip-btn ${isEditing ? 'chip-btn--active' : ''}`}
              onClick={() => {
                setEditUrl(item.originalUrl)
                setEditExpiry('keep')
                setEditError(null)
                setIsEditing((prev) => !prev)
              }}
            >
              {isEditing ? 'Close' : 'Edit'}
            </button>
          )}
          {onDelete && (
            <button
              type="button"
              className="btn btn-danger-ghost"
              onClick={() => onDelete(item.shortCode)}
              disabled={isDeleting}
              aria-label={`Delete ${item.shortCode}`}
            >
              {isDeleting ? 'Deleting...' : 'Delete'}
            </button>
          )}
        </div>
      </div>

      {item.title && item.title !== item.originalUrl && (
        <p className="item-title">{item.title}</p>
      )}
      {item.summary && <p className="item-summary">{item.summary}</p>}

      {item.tags.length > 0 && (
        <div className="tag-row">
          {item.tags.map((tag) => (
            <span key={tag} className="tag-chip">
              {tag}
            </span>
          ))}
        </div>
      )}

      <div className="link-item-bottom">
        <span className="item-original-url" title={item.originalUrl}>
          {item.originalUrl}
        </span>
        <span>{formatTimestamp(item.createdAt)}</span>
      </div>

      {showQr && qrDataUrl && (
        <div className="qr-panel">
          <img src={qrDataUrl} alt={`QR code for ${item.shortUrl}`} className="qr-image" />
          <div className="qr-meta">
            <span className="field-label">QR code for /{item.shortCode}</span>
            <a
              href={qrDataUrl}
              download={`${item.shortCode}-qr.png`}
              className="btn btn-secondary"
            >
              Download QR PNG
            </a>
          </div>
        </div>
      )}

      {showDetails && (
        <div className="detail-panel">
          {isLoadingDetails ? (
            <div className="skeleton-line" style={{ width: '100%', height: '38px' }} />
          ) : detailError ? (
            <div className="banner-error" role="alert">
              {detailError}
            </div>
          ) : (
            <div className="detail-grid">
              <div className="detail-cell">
                <span className="detail-label">Short Code</span>
                <span className="detail-value">/{(detailData ?? item).shortCode}</span>
              </div>
              <div className="detail-cell">
                <span className="detail-label">Total Clicks</span>
                <span className="detail-value">{(detailData ?? item).clickCount}</span>
              </div>
              <div className="detail-cell">
                <span className="detail-label">Vector Status</span>
                <span className="detail-value">
                  {(detailData ?? item).ragIndexed ? 'Indexed' : 'Not Indexed'}
                </span>
              </div>
              <div className="detail-cell">
                <span className="detail-label">Created At</span>
                <span className="detail-value">
                  {formatTimestamp((detailData ?? item).createdAt)}
                </span>
              </div>
              <div className="detail-cell">
                <span className="detail-label">Expiration</span>
                <span className="detail-value">
                  {(detailData ?? item).expiresAt
                    ? formatTimestamp((detailData ?? item).expiresAt ?? '')
                    : 'Never expires'}
                </span>
              </div>
            </div>
          )}
        </div>
      )}

      {isEditing && (
        <form className="edit-drawer form-stack" onSubmit={handleSaveEdit} noValidate>
          <div className="field-group">
            <label className="field-label" htmlFor={`edit-url-${item.shortCode}`}>
              Update destination URL
            </label>
            <input
              id={`edit-url-${item.shortCode}`}
              type="url"
              className="text-input"
              value={editUrl}
              onChange={(event) => setEditUrl(event.target.value)}
              disabled={isSaving}
            />
          </div>

          <div className="slug-controls">
            <div className="field-group">
              <label className="field-label" htmlFor={`edit-expiry-${item.shortCode}`}>
                Update expiration
              </label>
              <select
                id={`edit-expiry-${item.shortCode}`}
                className="select-input"
                value={editExpiry}
                onChange={(event) => setEditExpiry(event.target.value as LinkEditExpiryOption)}
                disabled={isSaving}
              >
                <option value="keep">Keep existing expiration</option>
                <option value="never">Clear expiration (Never expire)</option>
                <option value="1h">Expire in 1 Hour</option>
                <option value="24h">Expire in 24 Hours</option>
                <option value="7d">Expire in 7 Days</option>
                <option value="30d">Expire in 30 Days</option>
              </select>
            </div>
            <div style={{ display: 'flex', alignItems: 'flex-end' }}>
              <button type="submit" className="btn btn-primary" disabled={isSaving}>
                {isSaving ? 'Saving...' : 'Save Changes'}
              </button>
            </div>
          </div>

          {editError && (
            <div className="banner-error" role="alert">
              {editError}
            </div>
          )}
        </form>
      )}
    </li>
  )
}
