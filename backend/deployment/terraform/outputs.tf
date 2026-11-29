output "namespace" {
  description = "Provisioned Kubernetes namespace"
  value       = kubernetes_namespace.url_shorter.metadata[0].name
}

output "helm_release_name" {
  description = "Deployed Helm release name"
  value       = helm_release.url_shorter_backend.name
}

output "helm_release_status" {
  description = "Helm release deployment status"
  value       = helm_release.url_shorter_backend.status
}
