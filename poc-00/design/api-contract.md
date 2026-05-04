# REST API Contract Specification

**專案**: SimBank Customer Onboarding  
**日期**: 2026-05-04  
**API 版本**: v1  
**Base URL**: `https://api.simbank.com/api/v1`  
**相關文件**: [`architecture-decision-record.md`](architecture-decision-record.md), [`domain-model.md`](domain-model.md), [`bdd-scenarios.md`](bdd-scenarios.md)

---

## 概述

本文件定義 Customer Onboarding 的 RESTful API 規格，遵循：
- REST 最佳實踐
- OpenAPI 3.0 規範
- HTTP 狀態碼標準
- JSON API 慣例

---

## API Endpoints

### 1. 建立開戶申請

**Endpoint**: `POST /applications`  
**描述**: 提交新的開戶申請  
**認證**: Required (Bearer Token)

#### Request

**Headers**:
```http
POST /api/v1/applications HTTP/1.1
Host: api.simbank.com
Content-Type: application/json
Authorization: Bearer <access_token>
X-Request-ID: <uuid>
```

**Body**:
```json
{
  "nationalId": "A123456789",
  "phoneNumber": "0912345678",
  "accountType": "SAVINGS"
}
```

**Schema**:
```yaml
CreateApplicationRequest:
  type: object
  required:
    - nationalId
    - phoneNumber
    - accountType
  properties:
    nationalId:
      type: string
      pattern: '^[A-Z][0-9]{9}$'
      description: 台灣身分證字號（10碼）
      example: "A123456789"
    phoneNumber:
      type: string
      pattern: '^09[0-9]{8}$'
      description: 台灣手機號碼（10碼，09開頭）
      example: "0912345678"
    accountType:
      type: string
      enum: [SAVINGS, CHECKING]
      description: 帳戶類型
      example: "SAVINGS"
```

#### Response - Success (201 Created)

**Headers**:
```http
HTTP/1.1 201 Created
Content-Type: application/json
Location: /api/v1/applications/550e8400-e29b-41d4-a716-446655440000
X-Request-ID: <uuid>
```

**Body**:
```json
{
  "applicationId": "550e8400-e29b-41d4-a716-446655440000",
  "nationalId": "A123456789",
  "phoneNumber": "0912345678",
  "accountType": "SAVINGS",
  "accountNumber": "004202605040001",
  "status": "APPROVED",
  "createdAt": "2026-05-04T10:00:00Z",
  "approvedAt": "2026-05-04T10:00:01Z"
}
```

**Schema**:
```yaml
ApplicationResponse:
  type: object
  properties:
    applicationId:
      type: string
      format: uuid
      description: 申請唯一識別碼
    nationalId:
      type: string
      description: 身分證字號
    phoneNumber:
      type: string
      description: 手機號碼
    accountType:
      type: string
      enum: [SAVINGS, CHECKING]
      description: 帳戶類型
    accountNumber:
      type: string
      pattern: '^004[0-9]{12}$'
      description: 帳號（15碼）
      example: "004202605040001"
    status:
      type: string
      enum: [PENDING, APPROVED, REJECTED]
      description: 申請狀態
    createdAt:
      type: string
      format: date-time
      description: 申請建立時間（ISO 8601）
    approvedAt:
      type: string
      format: date-time
      description: 申請核准時間（ISO 8601）
      nullable: true
```

#### Response - Bad Request (400)

**場景**: 輸入驗證失敗（BR-001）

```json
{
  "error": {
    "code": "ERR_ID",
    "message": "身分證字號必須為 10 碼，實際長度: 5",
    "field": "nationalId",
    "timestamp": "2026-05-04T10:00:00Z",
    "requestId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

**Schema**:
```yaml
ErrorResponse:
  type: object
  properties:
    error:
      type: object
      properties:
        code:
          type: string
          description: 錯誤代碼
          enum: [ERR_ID, ERR_DUPLICATE, ERR_KYC_FAIL, ERR_SYSTEM]
        message:
          type: string
          description: 錯誤訊息（人類可讀）
        field:
          type: string
          description: 錯誤欄位（可選）
          nullable: true
        timestamp:
          type: string
          format: date-time
          description: 錯誤發生時間
        requestId:
          type: string
          format: uuid
          description: 請求追蹤 ID
```

#### Response - Conflict (409)

**場景**: 重複開戶（BR-002）

```json
{
  "error": {
    "code": "ERR_DUPLICATE",
    "message": "身分證字號 A123456789 已存在",
    "field": "nationalId",
    "timestamp": "2026-05-04T10:00:00Z",
    "requestId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

#### Response - Unprocessable Entity (422)

**場景**: KYC 驗證失敗（BR-003）

```json
{
  "error": {
    "code": "ERR_KYC_FAIL",
    "message": "KYC 驗證失敗: 信用評分不足",
    "field": null,
    "timestamp": "2026-05-04T10:00:00Z",
    "requestId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

#### Response - Internal Server Error (500)

**場景**: 系統錯誤

```json
{
  "error": {
    "code": "ERR_SYSTEM",
    "message": "系統暫時無法處理您的請求，請稍後再試",
    "field": null,
    "timestamp": "2026-05-04T10:00:00Z",
    "requestId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

---

### 2. 查詢申請狀態

**Endpoint**: `GET /applications/{applicationId}`  
**描述**: 查詢特定申請的狀態  
**認證**: Required (Bearer Token)

#### Request

**Headers**:
```http
GET /api/v1/applications/550e8400-e29b-41d4-a716-446655440000 HTTP/1.1
Host: api.simbank.com
Authorization: Bearer <access_token>
X-Request-ID: <uuid>
```

**Path Parameters**:
```yaml
applicationId:
  type: string
  format: uuid
  description: 申請唯一識別碼
  required: true
```

#### Response - Success (200 OK)

**Body**:
```json
{
  "applicationId": "550e8400-e29b-41d4-a716-446655440000",
  "nationalId": "A123456789",
  "phoneNumber": "0912345678",
  "accountType": "SAVINGS",
  "accountNumber": "004202605040001",
  "status": "APPROVED",
  "createdAt": "2026-05-04T10:00:00Z",
  "approvedAt": "2026-05-04T10:00:01Z"
}
```

#### Response - Not Found (404)

```json
{
  "error": {
    "code": "ERR_NOT_FOUND",
    "message": "申請 550e8400-e29b-41d4-a716-446655440000 不存在",
    "field": "applicationId",
    "timestamp": "2026-05-04T10:00:00Z",
    "requestId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

---

### 3. 查詢客戶的所有申請

**Endpoint**: `GET /applications`  
**描述**: 查詢當前客戶的所有申請（分頁）  
**認證**: Required (Bearer Token)

#### Request

**Headers**:
```http
GET /api/v1/applications?page=0&size=20&sort=createdAt,desc HTTP/1.1
Host: api.simbank.com
Authorization: Bearer <access_token>
X-Request-ID: <uuid>
```

**Query Parameters**:
```yaml
page:
  type: integer
  minimum: 0
  default: 0
  description: 頁碼（從 0 開始）

size:
  type: integer
  minimum: 1
  maximum: 100
  default: 20
  description: 每頁筆數

sort:
  type: string
  default: "createdAt,desc"
  description: 排序欄位與方向
  example: "createdAt,desc"
```

#### Response - Success (200 OK)

**Body**:
```json
{
  "content": [
    {
      "applicationId": "550e8400-e29b-41d4-a716-446655440000",
      "nationalId": "A123456789",
      "phoneNumber": "0912345678",
      "accountType": "SAVINGS",
      "accountNumber": "004202605040001",
      "status": "APPROVED",
      "createdAt": "2026-05-04T10:00:00Z",
      "approvedAt": "2026-05-04T10:00:01Z"
    }
  ],
  "page": {
    "number": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1
  }
}
```

**Schema**:
```yaml
PagedApplicationResponse:
  type: object
  properties:
    content:
      type: array
      items:
        $ref: '#/components/schemas/ApplicationResponse'
    page:
      type: object
      properties:
        number:
          type: integer
          description: 當前頁碼
        size:
          type: integer
          description: 每頁筆數
        totalElements:
          type: integer
          description: 總筆數
        totalPages:
          type: integer
          description: 總頁數
```

---

## HTTP 狀態碼對照表

| 狀態碼 | 說明 | 使用場景 |
|--------|------|----------|
| 200 OK | 成功 | GET 請求成功 |
| 201 Created | 已建立 | POST 建立申請成功 |
| 400 Bad Request | 請求錯誤 | 輸入驗證失敗（BR-001） |
| 401 Unauthorized | 未授權 | 缺少或無效的 Bearer Token |
| 403 Forbidden | 禁止存取 | 無權限存取該資源 |
| 404 Not Found | 找不到資源 | 申請 ID 不存在 |
| 409 Conflict | 衝突 | 重複開戶（BR-002） |
| 422 Unprocessable Entity | 無法處理 | KYC 驗證失敗（BR-003） |
| 500 Internal Server Error | 伺服器錯誤 | 系統內部錯誤 |
| 503 Service Unavailable | 服務不可用 | 系統維護中 |

---

## 錯誤代碼對照表

| 錯誤代碼 | HTTP 狀態碼 | 說明 | 對應商業規則 |
|----------|-------------|------|--------------|
| ERR_ID | 400 | 身分證字號格式錯誤 | BR-001 |
| ERR_DUPLICATE | 409 | 重複開戶 | BR-002 |
| ERR_KYC_FAIL | 422 | KYC 驗證失敗 | BR-003 |
| ERR_SYSTEM | 500 | 系統錯誤 | - |
| ERR_NOT_FOUND | 404 | 資源不存在 | - |

**Legacy 相容性**:
- 保留 Legacy 錯誤代碼 `ERR_ID`, `ERR_DUPLICATE`, `ERR_KYC_FAIL`, `ERR_SYSTEM`
- 成功回應格式從 `OK:<account>` 改為結構化 JSON

---

## 認證與授權

### Bearer Token 認證

所有 API 請求必須包含有效的 Bearer Token：

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
```

### Token 格式（JWT）

```json
{
  "sub": "A123456789",
  "iss": "https://auth.simbank.com",
  "aud": "https://api.simbank.com",
  "exp": 1746345600,
  "iat": 1746342000,
  "scope": "onboarding:create onboarding:read"
}
```

### 權限範圍（Scopes）

| Scope | 說明 | 允許操作 |
|-------|------|----------|
| `onboarding:create` | 建立申請 | POST /applications |
| `onboarding:read` | 查詢申請 | GET /applications, GET /applications/{id} |
| `onboarding:admin` | 管理員權限 | 所有操作 |

---

## 請求追蹤

### X-Request-ID Header

所有請求應包含 `X-Request-ID` Header 用於追蹤：

```http
X-Request-ID: 550e8400-e29b-41d4-a716-446655440000
```

- 若客戶端未提供，伺服器會自動產生
- 回應會包含相同的 `X-Request-ID`
- 用於日誌關聯與問題追蹤

---

## 速率限制（Rate Limiting）

### 限制規則

| 端點 | 限制 | 時間窗口 |
|------|------|----------|
| POST /applications | 10 次 | 每分鐘 |
| GET /applications | 100 次 | 每分鐘 |
| GET /applications/{id} | 100 次 | 每分鐘 |

### 回應 Headers

```http
X-RateLimit-Limit: 10
X-RateLimit-Remaining: 9
X-RateLimit-Reset: 1746342060
```

### 超過限制（429 Too Many Requests）

```json
{
  "error": {
    "code": "ERR_RATE_LIMIT",
    "message": "請求次數過多，請稍後再試",
    "field": null,
    "timestamp": "2026-05-04T10:00:00Z",
    "requestId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

---

## CORS 設定

### 允許的來源

```yaml
allowed_origins:
  - https://www.simbank.com
  - https://mobile.simbank.com
  - https://admin.simbank.com
```

### 允許的方法

```yaml
allowed_methods:
  - GET
  - POST
  - OPTIONS
```

### 允許的 Headers

```yaml
allowed_headers:
  - Authorization
  - Content-Type
  - X-Request-ID
```

---

## 版本控制

### URL 版本控制

使用 URL 路徑進行版本控制：

```
https://api.simbank.com/api/v1/applications
https://api.simbank.com/api/v2/applications  # 未來版本
```

### 版本生命週期

| 版本 | 狀態 | 支援期限 |
|------|------|----------|
| v1 | Current | 2026-05-04 ~ 2027-05-04 |
| v2 | Planned | TBD |

### 棄用政策

- 新版本發布後，舊版本至少支援 12 個月
- 棄用前 6 個月會發出通知
- 回應會包含 `Deprecation` Header

```http
Deprecation: Sun, 04 May 2027 00:00:00 GMT
Link: <https://api.simbank.com/api/v2/applications>; rel="successor-version"
```

---

## OpenAPI 3.0 規格摘要

完整的 OpenAPI 規格將在 STEP 3 (Code Mode) 產生為 `openapi.yaml`。

### 基本資訊

```yaml
openapi: 3.0.3
info:
  title: SimBank Customer Onboarding API
  version: 1.0.0
  description: Customer onboarding service for SimBank
  contact:
    name: API Support
    email: api-support@simbank.com
  license:
    name: Proprietary

servers:
  - url: https://api.simbank.com/api/v1
    description: Production
  - url: https://api-staging.simbank.com/api/v1
    description: Staging
  - url: http://localhost:8080/api/v1
    description: Local Development
```

---

## 測試資料

### Postman Collection

提供 Postman Collection 用於 API 測試：

```json
{
  "info": {
    "name": "SimBank Onboarding API",
    "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
  },
  "item": [
    {
      "name": "Create Application - Success",
      "request": {
        "method": "POST",
        "url": "{{baseUrl}}/applications",
        "header": [
          {
            "key": "Authorization",
            "value": "Bearer {{accessToken}}"
          }
        ],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"nationalId\": \"A123456789\",\n  \"phoneNumber\": \"0912345678\",\n  \"accountType\": \"SAVINGS\"\n}"
        }
      }
    }
  ]
}
```

---

## 監控與可觀測性

### 健康檢查端點

```http
GET /actuator/health HTTP/1.1
```

**回應**:
```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP"
    },
    "kafka": {
      "status": "UP"
    },
    "kycService": {
      "status": "UP"
    }
  }
}
```

### Metrics 端點

```http
GET /actuator/metrics HTTP/1.1
```

**關鍵指標**:
- `http.server.requests`: HTTP 請求統計
- `application.created.total`: 建立申請總數
- `application.approved.total`: 核准申請總數
- `application.rejected.total`: 拒絕申請總數

---

## 總結

此 API Contract 設計達成以下目標：

1. ✅ **RESTful 設計**: 遵循 REST 最佳實踐
2. ✅ **清晰的錯誤處理**: 結構化錯誤回應與明確的錯誤代碼
3. ✅ **Legacy 相容**: 保留 `ERR_*` 錯誤代碼
4. ✅ **安全性**: Bearer Token 認證與權限控制
5. ✅ **可追蹤性**: Request ID 與結構化日誌
6. ✅ **可擴展性**: 版本控制與分頁支援

**下一步**: 在 STEP 3 (Code Mode) 實作 REST Controller 與 OpenAPI 規格檔案