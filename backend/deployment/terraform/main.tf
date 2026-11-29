terraform {
  required_version = ">= 1.6.0"

  required_providers {
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "~> 2.35"
    }
    helm = {
      source  = "hashicorp/helm"
      version = "~> 2.17"
    }
  }
}

provider "kubernetes" {
  config_path = var.kubeconfig_path
}

provider "helm" {
  kubernetes {
    config_path = var.kubeconfig_path
  }
}

resource "kubernetes_namespace" "url_shorter" {
  metadata {
    name = var.namespace
    labels = {
      "app.kubernetes.io/managed-by" = "terraform"
    }
  }
}

resource "kubernetes_secret" "backend_secrets" {
  metadata {
    name      = "url-shorter-backend-secrets"
    namespace = kubernetes_namespace.url_shorter.metadata[0].name
  }

  data = {
    POSTGRES_PASSWORD = var.postgres_password
    AI_API_KEY        = var.ai_api_key
    JWT_SECRET        = var.jwt_secret
  }

  type = "Opaque"
}

resource "helm_release" "url_shorter_backend" {
  name       = "url-shorter-backend"
  namespace  = kubernetes_namespace.url_shorter.metadata[0].name
  chart      = "${path.module}/../helm/url-shorter-backend"
  wait       = true
  timeout    = 300

  set {
    name  = "image.repository"
    value = var.image_repository
  }

  set {
    name  = "image.tag"
    value = var.image_tag
  }

  set {
    name  = "replicaCount"
    value = var.replica_count
  }

  depends_on = [kubernetes_secret.backend_secrets]
}
