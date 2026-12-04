import { useCallback, useEffect, useState } from 'react'
import { fetchAuditLogs } from '../api/urlApi'
import type { AuditLogResponse } from '../types/url'

interface AuditPanelProps {
  refreshSignal: number
}

function formatAuditTime(iso: string): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  })
}

function outcomeClass(outcome: string): string {
  if (outcome === 'SUCCESS') {
    return 'pill pill--safe'
  }
  if (outcome === 'FAILURE' || outcome === 'DENIED' || outcome === 'BLOCKED') {
    return 'pill pill--danger'
  }
  return 'pill pill--caution'
}

export function AuditPanel({ refreshSignal }: AuditPanelProps) {
  const [logs, setLogs] = useState<AuditLogResponse[]>([])
  const [availableEventTypes, setAvailableEventTypes] = useState<string[]>([])
  const [selectedEventType, setSelectedEventType] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const loadAudit = useCallback(async (targetPage: number, eventFilter: string) => {
    setIsLoading(true)
    setError(null)
    try {
      const data = await fetchAuditLogs(targetPage, 10, eventFilter)
      setLogs(data.content ?? [])
      setAvailableEventTypes(data.availableEventTypes ?? [])
      setPage(data.page ?? 0)
      setTotalPages(data.totalPages ?? 0)
      setTotalElements(data.totalElements ?? 0)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load audit log history.')
    } finally {
      setIsLoading(false)
    }
  }, [])

  useEffect(() => {
    let active = true

    const syncInitialAudit = async () => {
      try {
        const data = await fetchAuditLogs(0, 10, selectedEventType)
        if (active) {
          setLogs(data.content)
          setAvailableEventTypes(data.availableEventTypes)
          setPage(data.page)
          setTotalPages(data.totalPages)
          setTotalElements(data.totalElements)
          setError(null)
        }
      } catch (err) {
        if (active) {
          setError(err instanceof Error ? err.message : 'Unable to load audit log history.')
        }
      } finally {
        if (active) {
          setIsLoading(false)
        }
      }
    }

    void syncInitialAudit()
    return () => {
      active = false
    }
  }, [refreshSignal, selectedEventType])

  return (
    <div className="form-stack tab-stage">
      <div className="result-top" style={{ marginBottom: 0 }}>
        <p className="card-sub" style={{ margin: 0 }}>
          Recorded security and lifecycle events for your account ({totalElements} matching)
        </p>
        <div className="link-item-actions">
          <label className="sr-only" htmlFor="audit-event-filter">
            Filter by event type
          </label>
          <select
            id="audit-event-filter"
            className="select-input"
            style={{ width: 'auto', padding: '7px 12px', fontSize: '0.84rem' }}
            value={selectedEventType}
            onChange={(event) => {
              const nextType = event.target.value
              setSelectedEventType(nextType)
              void loadAudit(0, nextType)
            }}
          >
            <option value="">All events</option>
            {availableEventTypes.map((eventType) => (
              <option key={eventType} value={eventType}>
                {eventType}
              </option>
            ))}
          </select>
          <button
            type="button"
            className="chip-btn"
            onClick={() => void loadAudit(page, selectedEventType)}
            disabled={isLoading}
          >
            Refresh
          </button>
        </div>
      </div>

      {error && (
        <div className="banner-error" role="alert">
          {error}
        </div>
      )}

      {isLoading ? (
        <div className="skeleton-stack" aria-hidden="true">
          <div className="skeleton-card" />
          <div className="skeleton-card" />
        </div>
      ) : logs.length === 0 ? (
        <div className="empty-state">No audit records match this filter.</div>
      ) : (
        <>
          <div className="audit-table-wrap">
            <table className="audit-table">
              <thead>
                <tr>
                  <th>Event</th>
                  <th>Outcome</th>
                  <th>Target</th>
                  <th>Request ID</th>
                  <th>IP Address</th>
                  <th>Timestamp</th>
                </tr>
              </thead>
              <tbody>
                {logs.map((entry) => (
                  <tr key={entry.id}>
                    <td className="mono-cell">{entry.eventType}</td>
                    <td>
                      <span className={outcomeClass(entry.outcome)}>{entry.outcome}</span>
                    </td>
                    <td>{entry.targetId || entry.targetType || 'System'}</td>
                    <td className="mono-cell">{entry.requestId || 'system'}</td>
                    <td className="mono-cell">{entry.ipAddress || 'unknown'}</td>
                    <td>{formatAuditTime(entry.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {totalPages > 1 && (
            <div className="pagination">
              <button
                type="button"
                className="chip-btn"
                disabled={page === 0}
                onClick={() => void loadAudit(page - 1, selectedEventType)}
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
                onClick={() => void loadAudit(page + 1, selectedEventType)}
              >
                Next
              </button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
