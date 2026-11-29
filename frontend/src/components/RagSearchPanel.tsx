import { useMemo, useState, type SubmitEvent } from 'react'
import { askRag } from '../api/urlApi'
import type { AiStatusResponse, RagAskResponse, ShortUrlResponse } from '../types/url'
import { LinkCard } from './LinkCard'

interface RagSearchPanelProps {
  recentUrls: ShortUrlResponse[]
  aiStatus: AiStatusResponse | null
}

export function RagSearchPanel({ recentUrls, aiStatus }: RagSearchPanelProps) {
  const [question, setQuestion] = useState('')
  const [topK, setTopK] = useState(4)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [result, setResult] = useState<RagAskResponse | null>(null)

  const dynamicSuggestions = useMemo(() => {
    const categories = Array.from(
      new Set(
        recentUrls
          .map((item) => item.category?.trim())
          .filter((cat): cat is string => Boolean(cat)),
      ),
    ).slice(0, 3)

    return categories.map((cat) => `Summarize my saved ${cat} links`)
  }, [recentUrls])

  const runSearch = async (queryText: string) => {
    const trimmed = queryText.trim()
    if (!trimmed) {
      setError('Enter a question to search across your saved links.')
      return
    }

    setError(null)
    setIsLoading(true)
    try {
      const response = await askRag(trimmed, topK)
      setResult(response)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Semantic search could not complete.')
    } finally {
      setIsLoading(false)
    }
  }

  const handleSubmit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    void runSearch(question)
  }

  return (
    <div className="form-stack tab-stage">
      {aiStatus && !aiStatus.aiEnabled && (
        <div className="banner-error" role="status">
          {aiStatus.message}
        </div>
      )}

      <p className="card-sub" style={{ marginBottom: 4 }}>
        Search your saved archive by meaning with owner filtered pgvector retrieval.
      </p>

      <form className="input-row" onSubmit={handleSubmit} noValidate>
        <input
          type="text"
          className="text-input"
          placeholder="Ask a question about your saved links"
          value={question}
          onChange={(event) => {
            setQuestion(event.target.value)
            if (error) setError(null)
          }}
          disabled={isLoading}
        />
        <label className="sr-only" htmlFor="rag-topk-select">
          Result limit
        </label>
        <select
          id="rag-topk-select"
          className="select-input"
          style={{ width: 'auto', minWidth: '124px' }}
          value={topK}
          onChange={(event) => setTopK(Number(event.target.value))}
          disabled={isLoading}
        >
          <option value={2}>Top 2 sources</option>
          <option value={4}>Top 4 sources</option>
          <option value={6}>Top 6 sources</option>
          <option value={10}>Top 10 sources</option>
        </select>
        <button type="submit" className="btn btn-primary" disabled={isLoading}>
          {isLoading ? 'Searching...' : 'Search Links'}
        </button>
      </form>

      {dynamicSuggestions.length > 0 && (
        <div className="chip-row">
          {dynamicSuggestions.map((prompt) => (
            <button
              key={prompt}
              type="button"
              className="chip-btn"
              onClick={() => {
                setQuestion(prompt)
                void runSearch(prompt)
              }}
              disabled={isLoading}
            >
              {prompt}
            </button>
          ))}
        </div>
      )}

      {error && (
        <div className="banner-error" role="alert">
          {error}
        </div>
      )}

      {isLoading && (
        <div className="skeleton-stack" aria-hidden="true">
          <div className="skeleton-card" />
          <div className="skeleton-card" />
        </div>
      )}

      {!isLoading && result && (
        <div className="form-stack tab-stage">
          <div className="result-panel">
            <span className="section-kicker">Grounded Answer</span>
            <p className="chat-text">{result.answer}</p>
          </div>

          {result.sources.length > 0 && (
            <div className="form-stack">
              <span className="field-label">
                Matched Sources ({result.sources.length})
              </span>
              <ul className="links-grid">
                {result.sources.map((source) => (
                  <LinkCard key={source.shortCode} item={source} />
                ))}
              </ul>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
