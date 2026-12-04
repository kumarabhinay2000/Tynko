export interface UserProfile {
  id: number
  username: string
  email: string
  role: string
}

export interface AuthResponse {
  token: string
  tokenType: string
  expiresInMs: number
  user: UserProfile
}

export interface ShortUrlResponse {
  shortCode: string
  shortUrl: string
  originalUrl: string
  createdAt: string
  expiresAt: string | null
  expired: boolean
  clickCount: number
  title: string | null
  summary: string | null
  category: string | null
  tags: string[]
  safetyStatus: string | null
  ragIndexed: boolean
}

export interface PagedUrlResponse {
  content: ShortUrlResponse[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface LinkAnalysisResponse {
  url: string
  title: string
  summary: string
  category: string
  tags: string[]
  suggestedSlugs: string[]
  safetyStatus: string
  safetyReason: string
}

export interface RagAskResponse {
  answer: string
  sources: ShortUrlResponse[]
}

export interface AiChatResponse {
  reply: string
  relatedLinks: ShortUrlResponse[]
}

export interface AiStatusResponse {
  aiEnabled: boolean
  vectorStoreAvailable: boolean
  chatProvider: string
  embeddingProvider: string
  chatModel: string
  embeddingModel: string
  message: string
}

export interface SystemInfoResponse {
  serviceName: string
  maxUrlLength: number
  slugMinLength: number
  slugMaxLength: number
  usernameMinLength: number
  passwordMinLength: number
  aiRequestsPerMinute: number
  shortenRequestsPerMinute: number
  redirectRequestsPerMinute: number
  googleAuthEnabled?: boolean
  googleClientId?: string | null
  aiStatus: AiStatusResponse
}

export interface AuditLogResponse {
  id: number
  eventType: string
  outcome: string
  actorId: number | null
  actorUsername: string | null
  targetType: string | null
  targetId: string | null
  ipAddress: string | null
  requestId: string | null
  details: string | null
  createdAt: string
}

export interface PagedAuditResponse {
  content: AuditLogResponse[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  availableEventTypes: string[]
}

export interface ApiErrorResponse {
  message?: string
  timestamp?: string
}
