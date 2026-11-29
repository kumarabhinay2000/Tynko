output "namespace" {
  value = kubernetes_namespace.url_shorter.metadata[0].name
}

output "helm_release_name" {
  value = helm_release.url_shorter_frontend.name
}

output "frontend_host" {
  value = var.ingress_host
}
