variable "kubeconfig_path" {
  type        = string
  description = "Path to kubeconfig file"
  default     = "~/.kube/config"
}

variable "namespace" {
  type        = string
  description = "Target Kubernetes namespace"
  default     = "url-shorter"
}

variable "image_repository" {
  type        = string
  description = "Container repository for url-shorter-frontend"
  default     = "ghcr.io/your-org/url-shorter-frontend"
}

variable "image_tag" {
  type        = string
  description = "Docker image tag to deploy"
  default     = "latest"
}

variable "replica_count" {
  type        = number
  description = "Number of frontend pod replicas"
  default     = 2
}

variable "ingress_host" {
  type        = string
  description = "Public domain host for frontend Ingress"
  default     = "app.sho.rt"
}
