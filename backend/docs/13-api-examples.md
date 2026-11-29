# 13 — End-to-End API Examples (`curl` & PowerShell)

All examples assume the backend is running locally on `http://localhost:8080`.

---

## 0. Register or Sign In to Obtain a JWT Token

### `curl`
```bash
# Register a new account and capture token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","email":"alice@example.com","password":"Password123!"}' \
  | python -c "import sys, json; print(json.load(sys.stdin)['token'])")

# Or sign in to an existing account
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"usernameOrEmail":"alice@example.com","password":"Password123!"}' \
  | python -c "import sys, json; print(json.load(sys.stdin)['token'])")
```

### PowerShell
```powershell
$auth = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/auth/register" `
  -ContentType "application/json" `
  -Body '{"username":"alice","email":"alice@example.com","password":"Password123!"}'
$headers = @{ Authorization = "Bearer $($auth.token)" }
```

---

## 1. Public Health & AI Status

```bash
curl -s http://localhost:8080/actuator/health
curl -s http://localhost:8080/api/ai/status
```

---

## 2. Preview Link Metadata & Smart Slugs (`POST /api/ai/analyze`)

```bash
curl -s -X POST http://localhost:8080/api/ai/analyze \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://docs.spring.io/spring-ai/reference"}'
```

---

## 3. Create Short URL with Custom Slug & Expiration (`POST /api/urls`)

```bash
curl -i -X POST http://localhost:8080/api/urls \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://docs.spring.io/spring-ai/reference",
    "customSlug": "spring-ai-docs",
    "enrichWithAi": true,
    "expiresAt": "2027-12-31T23:59:59Z"
  }'
```

---

## 4. Test Public `302` Redirect Without Auth (`GET /{shortCode}`)

```bash
curl -i http://localhost:8080/spring-ai-docs
```

Expected: `HTTP/1.1 302`, `Location: https://docs.spring.io/spring-ai/reference`, and `X-Request-Id` header.

---

## 5. Paginated List & Single Link Inspection (`GET /api/urls`)

```bash
curl -s -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/urls?page=0&size=10"
curl -s -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/urls/spring-ai-docs"
```

---

## 6. Owner-Scoped RAG Q&A (`POST /api/ai/ask`)

```bash
curl -s -X POST http://localhost:8080/api/ai/ask \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"question":"Which saved link explains Spring AI?","topK":4}'
```

---

## 7. Persistent Multi-Turn Tool Chat (`POST /api/ai/chat`)

```bash
curl -s -X POST http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"message":"Show my top clicked links","conversationId":"demo-session-1"}'

curl -s -X POST http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"message":"Give me full details for the first one","conversationId":"demo-session-1"}'
```

---

## 8. Delete Owned Short URL & Clean Vector Store (`DELETE /api/urls/{shortCode}`)

```bash
curl -i -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/urls/spring-ai-docs
```
