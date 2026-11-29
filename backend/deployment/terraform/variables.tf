variable "kubeconfig_path" {
  description = "Path to kubeconfig file"
  type        = string
  default     = "~/.kube/config"
}

variable "namespace" {
  description = "Kubernetes namespace for URL Shortener"
  type        = string
  default     = "url-shorter"
}

variable "image_repository" {
  description = "Backend container image repository"
  type        = string
  default     = "ghcr.io/your-org/url-shorter-backend"
}

variable "image_tag" {
  description = "Backend container image tag"
  type        = string
  default     = "latest"
}

variable "replica_count" {
  description = "Number of backend pod replicas"
  type        = number
  default     = 2
}

variable "postgres_password" {
  description = "PostgreSQL password"
  type        = string
  sensitive   = true
}

variable "ai_api_key" {
  description = "Gemini or OpenAI API key"
  type        = string
  sensitive   = true
}

variable "jwt_secret" {
  description = "HS256 JWT signing secret (min 32 characters)"
  type        = string
  sensitive   = true
}
