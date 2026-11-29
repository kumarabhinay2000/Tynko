import { useMemo, useState, type SubmitEvent } from 'react'
import { sendAiChat } from '../api/urlApi'
import type { AiStatusResponse, ShortUrlResponse } from '../types/url'
import { LinkCard } from './LinkCard'

interface ChatTurn {
  id: number
  role: 'user' | 'assistant'
  text: string
  links?: ShortUrlResponse[]
}

interface AiChatPanelProps {
  recentUrls: ShortUrlResponse[]
  aiStatus: AiStatusResponse | null
  onLinksChanged: () => void
}

function createSessionId(): string {
  return typeof crypto !== 'undefined' && crypto.randomUUID
    ? crypto.randomUUID()
    : `chat-${Date.now()}`
}

export function AiChatPanel({ recentUrls, aiStatus, onLinksChanged }: AiChatPanelProps) {
  const [conversationId, setConversationId] = useState<string>(createSessionId)
  const [input, setInput] = useState('')
  const [messages, setMessages] = useState<ChatTurn[]>([])
  const [isSending, setIsSending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const dynamicPrompts = useMemo(() => {
    const prompts: string[] = []
    if (recentUrls.length > 0) {
      prompts.push('Show my top clicked links')
      prompts.push(`Inspect stats for ${recentUrls[0].shortCode}`)
    }
    return prompts
  }, [recentUrls])

  const handleResetChat = () => {
    setMessages([])
    setError(null)
    setConversationId(createSessionId())
  }

  const sendMessage = async (text: string) => {
    const trimmed = text.trim()
    if (!trimmed) {
      return
    }

    const userTurn: ChatTurn = { id: Date.now(), role: 'user', text: trimmed }
    setMessages((prev) => [...prev, userTurn])
    setInput('')
    setError(null)
    setIsSending(true)

    try {
      const response = await sendAiChat(trimmed, conversationId)
      const assistantTurn: ChatTurn = {
        id: Date.now() + 1,
        role: 'assistant',
        text: response.reply,
        links: response.relatedLinks,
      }
      setMessages((prev) => [...prev, assistantTurn])
      if (response.relatedLinks.length > 0) {
        onLinksChanged()
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Assistant request could not complete.')
    } finally {
      setIsSending(false)
    }
  }

  const handleSubmit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    void sendMessage(input)
  }

  return (
    <div className="form-stack tab-stage">
      {aiStatus && !aiStatus.aiEnabled && (
        <div className="banner-error" role="status">
          {aiStatus.message}
        </div>
      )}

      <div className="result-top" style={{ marginBottom: 0 }}>
        <p className="card-sub" style={{ margin: 0 }}>
          Session assistant backed by JDBC memory and user scoped link tools.
        </p>
        {messages.length > 0 && (
          <button
            type="button"
            className="chip-btn"
            onClick={handleResetChat}
            disabled={isSending}
          >
            New Session
          </button>
        )}
      </div>

      {dynamicPrompts.length > 0 && (
        <div className="chip-row" style={{ margin: 0 }}>
          {dynamicPrompts.map((prompt) => (
            <button
              key={prompt}
              type="button"
              className="chip-btn"
              onClick={() => void sendMessage(prompt)}
              disabled={isSending}
            >
              {prompt}
            </button>
          ))}
        </div>
      )}

      {messages.length > 0 ? (
        <div className="chat-thread">
          {messages.map((turn) => (
            <div key={turn.id} className={`chat-bubble chat-bubble--${turn.role}`}>
              <span className="chat-role">
                {turn.role === 'user' ? 'You' : 'Link Assistant'}
              </span>
              <p className="chat-text">{turn.text}</p>
              {turn.links && turn.links.length > 0 && (
                <ul className="links-grid" style={{ marginTop: 12 }}>
                  {turn.links.map((item) => (
                    <LinkCard key={item.shortCode} item={item} />
                  ))}
                </ul>
              )}
            </div>
          ))}
        </div>
      ) : (
        <div className="empty-state">
          Ask the assistant to shorten a URL, search saved items, or inspect your click totals.
        </div>
      )}

      {error && (
        <div className="banner-error" role="alert">
          {error}
        </div>
      )}

      <form className="input-row" onSubmit={handleSubmit} noValidate>
        <input
          type="text"
          className="text-input"
          placeholder="Write an instruction for your link assistant"
          value={input}
          onChange={(event) => setInput(event.target.value)}
          disabled={isSending}
        />
        <button type="submit" className="btn btn-primary" disabled={isSending}>
          {isSending ? 'Sending...' : 'Send'}
        </button>
      </form>
    </div>
  )
}
