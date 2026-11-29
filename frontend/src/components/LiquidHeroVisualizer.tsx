import { useState } from 'react'

interface LiquidHeroVisualizerProps {
  chatProvider?: string
  maxUrlLength?: number
}

export function LiquidHeroVisualizer({
  chatProvider = 'groq',
  maxUrlLength = 2048,
}: LiquidHeroVisualizerProps) {
  const [activeNode, setActiveNode] = useState<string | null>(null)

  return (
    <div className="liquid-visual-shell" aria-label="Interactive URL Routing Visualization">
      <div className="liquid-glass-stage">
        {/* Ambient liquid glow behind the prism */}
        <div className="liquid-prism-glow" />

        <svg
          viewBox="0 0 680 420"
          className="liquid-svg-canvas"
          preserveAspectRatio="xMidYMid meet"
          role="img"
          aria-label="Liquid glass routing prism connecting inbound URLs to short paths and QR codes"
        >
          <defs>
            {/* Gradients */}
            <linearGradient id="inboundBeam" x1="0%" y1="50%" x2="100%" y2="50%">
              <stop offset="0%" stopColor="#6366f1" stopOpacity="0.1" />
              <stop offset="70%" stopColor="#818cf8" stopOpacity="0.85" />
              <stop offset="100%" stopColor="#c7d2fe" stopOpacity="1" />
            </linearGradient>

            <linearGradient id="outboundGreen" x1="0%" y1="50%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="#c7d2fe" stopOpacity="1" />
              <stop offset="30%" stopColor="#38bdf8" stopOpacity="0.9" />
              <stop offset="100%" stopColor="#10b981" stopOpacity="0.85" />
            </linearGradient>

            <linearGradient id="outboundCyan" x1="0%" y1="50%" x2="100%" y2="40%">
              <stop offset="0%" stopColor="#c7d2fe" stopOpacity="1" />
              <stop offset="50%" stopColor="#38bdf8" stopOpacity="0.95" />
              <stop offset="100%" stopColor="#0284c7" stopOpacity="0.8" />
            </linearGradient>

            <linearGradient id="outboundPurple" x1="0%" y1="50%" x2="100%" y2="80%">
              <stop offset="0%" stopColor="#c7d2fe" stopOpacity="1" />
              <stop offset="50%" stopColor="#c084fc" stopOpacity="0.9" />
              <stop offset="100%" stopColor="#a855f7" stopOpacity="0.8" />
            </linearGradient>

            <linearGradient id="glassTop" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="#ffffff" stopOpacity="0.55" />
              <stop offset="100%" stopColor="#ffffff" stopOpacity="0.08" />
            </linearGradient>

            <linearGradient id="glassLeft" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="#818cf8" stopOpacity="0.4" />
              <stop offset="100%" stopColor="#1e1b4b" stopOpacity="0.15" />
            </linearGradient>

            <linearGradient id="glassRight" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="#38bdf8" stopOpacity="0.45" />
              <stop offset="100%" stopColor="#0f172a" stopOpacity="0.2" />
            </linearGradient>

            <filter id="liquidGlow" x="-20%" y="-20%" width="140%" height="140%">
              <feGaussianBlur stdDeviation="8" result="blur" />
              <feComposite in="SourceGraphic" in2="blur" operator="over" />
            </filter>
          </defs>

          {/* Background Concentric Radar Rings */}
          <circle cx="490" cy="190" r="160" fill="none" stroke="currentColor" strokeOpacity="0.07" strokeDasharray="3 6" />
          <circle cx="490" cy="190" r="110" fill="none" stroke="currentColor" strokeOpacity="0.08" />
          <circle cx="490" cy="190" r="60" fill="none" stroke="currentColor" strokeOpacity="0.12" />

          {/* Inbound Light Stream (Left to Center) */}
          <path
            d="M 60 120 C 170 120, 220 180, 280 190"
            fill="none"
            stroke="url(#inboundBeam)"
            strokeWidth="3.5"
            strokeLinecap="round"
          />
          <path
            d="M 40 200 C 150 200, 210 195, 280 195"
            fill="none"
            stroke="url(#inboundBeam)"
            strokeWidth="2.5"
            strokeLinecap="round"
            strokeDasharray="6 4"
            className="beam-pulse-1"
          />
          <path
            d="M 80 270 C 180 270, 220 215, 280 200"
            fill="none"
            stroke="url(#inboundBeam)"
            strokeWidth="3"
            strokeLinecap="round"
          />

          {/* Inbound Interactive Nodes */}
          <g
            className={`routing-node ${activeNode === 'longUrl' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('longUrl')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="60" cy="120" r="10" fill="#6366f1" fillOpacity="0.2" />
            <circle cx="60" cy="120" r="5" fill="#818cf8" filter="url(#liquidGlow)" />
            <text x="50" y="98" fill="currentColor" fontSize="11" fontWeight="600" opacity="0.8">
              Long URL
            </text>
          </g>

          <g
            className={`routing-node ${activeNode === 'ai' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('ai')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="40" cy="200" r="10" fill="#6366f1" fillOpacity="0.2" />
            <circle cx="40" cy="200" r="5" fill="#a5b4fc" filter="url(#liquidGlow)" />
            <text x="30" y="225" fill="currentColor" fontSize="11" fontWeight="600" opacity="0.8">
              AI Enrich
            </text>
          </g>

          <g
            className={`routing-node ${activeNode === 'slug' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('slug')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="80" cy="270" r="10" fill="#6366f1" fillOpacity="0.2" />
            <circle cx="80" cy="270" r="5" fill="#818cf8" filter="url(#liquidGlow)" />
            <text x="70" y="295" fill="currentColor" fontSize="11" fontWeight="600" opacity="0.8">
              Custom Slug
            </text>
          </g>

          {/* Central 3D Liquid Glass Prism */}
          <g className="prism-group" transform="translate(290, 125)">
            {/* Prism Top Face */}
            <polygon
              points="60,0 120,35 60,70 0,35"
              fill="url(#glassTop)"
              stroke="rgba(255, 255, 255, 0.45)"
              strokeWidth="1.5"
            />
            {/* Prism Left Face */}
            <polygon
              points="0,35 60,70 60,140 0,105"
              fill="url(#glassLeft)"
              stroke="rgba(255, 255, 255, 0.35)"
              strokeWidth="1.5"
            />
            {/* Prism Right Face */}
            <polygon
              points="60,70 120,35 120,105 60,140"
              fill="url(#glassRight)"
              stroke="rgba(255, 255, 255, 0.35)"
              strokeWidth="1.5"
            />
            {/* Internal Core Refraction Spark */}
            <circle cx="60" cy="70" r="14" fill="#38bdf8" opacity="0.6" filter="url(#liquidGlow)" />
            <circle cx="60" cy="70" r="5" fill="#ffffff" />
          </g>

          {/* Outbound Dispersed Beams (Center to Right) */}
          <path
            d="M 410 160 C 470 130, 520 80, 580 75"
            fill="none"
            stroke="url(#outboundGreen)"
            strokeWidth="3.5"
            strokeLinecap="round"
          />
          <path
            d="M 410 175 C 480 150, 530 135, 610 130"
            fill="none"
            stroke="url(#outboundCyan)"
            strokeWidth="3"
            strokeLinecap="round"
          />
          <path
            d="M 410 195 C 490 190, 540 190, 560 195"
            fill="none"
            stroke="url(#outboundGreen)"
            strokeWidth="4"
            strokeLinecap="round"
          />
          <path
            d="M 410 210 C 480 230, 530 255, 600 270"
            fill="none"
            stroke="url(#outboundCyan)"
            strokeWidth="3"
            strokeLinecap="round"
          />
          <path
            d="M 410 225 C 470 260, 510 310, 540 335"
            fill="none"
            stroke="url(#outboundPurple)"
            strokeWidth="3.5"
            strokeLinecap="round"
          />

          {/* Outbound Interactive Destination Nodes */}
          <g
            className={`routing-node ${activeNode === 'short' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('short')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="580" cy="75" r="10" fill="#10b981" fillOpacity="0.25" />
            <circle cx="580" cy="75" r="5" fill="#34d399" filter="url(#liquidGlow)" />
            <text x="596" y="80" fill="currentColor" fontSize="11" fontWeight="600">
              Short Link (302)
            </text>
          </g>

          <g
            className={`routing-node ${activeNode === 'qr' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('qr')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="610" cy="130" r="10" fill="#38bdf8" fillOpacity="0.25" />
            <circle cx="610" cy="130" r="5" fill="#38bdf8" filter="url(#liquidGlow)" />
            <text x="626" y="135" fill="currentColor" fontSize="11" fontWeight="600">
              Instant QR Code
            </text>
          </g>

          <g
            className={`routing-node ${activeNode === 'analytics' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('analytics')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="560" cy="195" r="11" fill="#10b981" fillOpacity="0.3" />
            <circle cx="560" cy="195" r="6" fill="#10b981" filter="url(#liquidGlow)" />
            <text x="576" y="200" fill="currentColor" fontSize="11" fontWeight="600">
              Live Click Tracker
            </text>
          </g>

          <g
            className={`routing-node ${activeNode === 'audit' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('audit')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="600" cy="270" r="10" fill="#38bdf8" fillOpacity="0.25" />
            <circle cx="600" cy="270" r="5" fill="#38bdf8" filter="url(#liquidGlow)" />
            <text x="616" y="275" fill="currentColor" fontSize="11" fontWeight="600">
              Owner Access Vault
            </text>
          </g>

          <g
            className={`routing-node ${activeNode === 'expire' ? 'is-active' : ''}`}
            onMouseEnter={() => setActiveNode('expire')}
            onMouseLeave={() => setActiveNode(null)}
          >
            <circle cx="540" cy="335" r="10" fill="#a855f7" fillOpacity="0.25" />
            <circle cx="540" cy="335" r="5" fill="#c084fc" filter="url(#liquidGlow)" />
            <text x="556" y="340" fill="currentColor" fontSize="11" fontWeight="600">
              Auto-Expiration
            </text>
          </g>
        </svg>
      </div>

      {/* Telemetry Chips (Clean, Liquid Glass Styled) */}
      <div className="liquid-chips-row">
        <span className="telemetry-chip">
          <span className="chip-indicator" />
          Engine {chatProvider}
        </span>
        <span className="telemetry-chip">
          <span className="chip-indicator chip-green" />
          Latency under 5ms
        </span>
        <span className="telemetry-chip">
          <span className="chip-indicator" />
          Max URL {maxUrlLength} chars
        </span>
      </div>
    </div>
  )
}
