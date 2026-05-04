# BDD Scenarios - Customer Onboarding

**專案**: SimBank Customer Onboarding  
**日期**: 2026-05-04  
**相關文件**: [`architecture-decision-record.md`](architecture-decision-record.md), [`domain-model.md`](domain-model.md)

---

## 概述

本文件定義 Customer Onboarding 的 BDD 驗收測試場景，涵蓋：
- 商業規則 BR-001 ~ BR-004
- ADR 驗收標準
- 正常流程與異常流程

這些場景將在 STEP 3 (Code Mode) 實作為 Cucumber Feature 檔案：`src/test/resources/features/onboarding.feature`

---

## Feature: 客戶開戶申請

```gherkin
# language: zh-TW
Feature: 客戶開戶申請
  作為 SimBank 客戶
  我想要申請開立新帳戶
  以便我可以使用銀行服務

  Background:
    Given 系統已啟動
    And 資料庫已清空
```

---

## Scenario 1: 身分證字號格式驗證（BR-001）

**標籤**: `@regression` `@br-001`  
**對應**: [`NationalId`](domain-model.md#nationalid-br-001) Value Object

```gherkin
  @regression @br-001
  Scenario Outline: 身分證字號格式驗證
    Given 客戶提供身分證字號 "<nationalId>"
    When  客戶提交開戶申請
      """
      {
        "nationalId": "<nationalId>",
        "phoneNumber": "0912345678",
        "accountType": "SAVINGS"
      }
      """
    Then  系統應回應 HTTP <statusCode>
    And   錯誤訊息應為 "<errorMessage>"

    Examples:
      | nationalId | statusCode | errorMessage                          |
      | 12345      | 400        | 身分證字號必須為 10 碼，實際長度: 5    |
      | A12345678  | 400        | 身分證字號必須為 10 碼，實際長度: 9    |
      | ABCDEFGHIJ | 400        | 身分證字號必須為 10 碼，實際長度: 10   |
      |            | 400        | 身分證字號不可為 null                 |
```

**驗收標準**:
- ✅ 身分證字號必須為 10 碼
- ✅ 不可為 null 或空字串
- ✅ 驗證在 Domain Layer 執行（[`NationalId`](domain-model.md#nationalid-br-001) 建構時）
- ✅ 不需要任何外部依賴（資料庫、API）

---

## Scenario 2: 重複開戶拒絕（BR-002）

**標籤**: `@smoke` `@br-002`  
**對應**: [`DuplicateCheckService`](domain-model.md#duplicatecheckservice)

```gherkin
  @smoke @br-002
  Scenario: 重複開戶應被拒絕
    Given 客戶 "A123456789" 已經開立帳戶 "004202605040001"
    When  相同客戶再次提交開戶申請
      """
      {
        "nationalId": "A123456789",
        "phoneNumber": "0912345678",
        "accountType": "SAVINGS"
      }
      """
    Then  系統應回應 HTTP 409 Conflict
    And   錯誤訊息應為 "身分證字號 A123456789 已存在"
    And   錯誤代碼應為 "ERR_DUPLICATE"
```

**驗收標準**:
- ✅ 同一身分證字號不可重複開戶
- ✅ 回傳明確的錯誤訊息與錯誤代碼
- ✅ 使用 [`CustomerRepository.existsByNationalId()`](domain-model.md#customerrepository) 檢查
- ✅ 相容 Legacy 錯誤代碼 `ERR_DUPLICATE`

---

## Scenario 3: KYC 驗證失敗（BR-003）

**標籤**: `@smoke` `@br-003`  
**對應**: [`KycVerificationPort`](domain-model.md#kycverificationport)

```gherkin
  @smoke @br-003
  Scenario: KYC 驗證失敗應拒絕開戶
    Given KYC 系統已啟動
    And   身分證字號 "B987654321" 的 KYC 驗證結果為 "FAIL"
    And   失敗原因為 "信用評分不足"
    When  客戶提交開戶申請
      """
      {
        "nationalId": "B987654321",
        "phoneNumber": "0923456789",
        "accountType": "SAVINGS"
      }
      """
    Then  系統應回應 HTTP 422 Unprocessable Entity
    And   錯誤訊息應為 "KYC 驗證失敗: 信用評分不足"
    And   錯誤代碼應為 "ERR_KYC_FAIL"
    And   申請狀態應為 "REJECTED"
```

**驗收標準**:
- ✅ KYC 驗證失敗時拒絕開戶
- ✅ 回傳明確的失敗原因
- ✅ 使用 [`KycVerificationPort.verify()`](domain-model.md#kycverificationport) 驗證
- ✅ 相容 Legacy 錯誤代碼 `ERR_KYC_FAIL`

---

## Scenario 4: 成功開戶（BR-004）

**標籤**: `@smoke` `@br-001` `@br-002` `@br-003` `@br-004`  
**對應**: 完整開戶流程

```gherkin
  @smoke @br-001 @br-002 @br-003 @br-004
  Scenario: 成功開戶並產生正確格式的帳號
    Given 客戶 "A123456789" 尚未開立帳戶
    And   KYC 驗證結果為 "PASS"
    And   當前日期為 "2026-05-04"
    And   當日序號為 1
    When  客戶提交開戶申請
      """
      {
        "nationalId": "A123456789",
        "phoneNumber": "0912345678",
        "accountType": "SAVINGS"
      }
      """
    Then  系統應回應 HTTP 201 Created
    And   回應應包含帳號 "004202605040001"
    And   帳號格式應符合 "004 + yyyyMMdd + 4位序號"
    And   申請狀態應為 "APPROVED"
    And   回應應包含以下欄位
      """
      {
        "applicationId": "<UUID>",
        "nationalId": "A123456789",
        "accountNumber": "004202605040001",
        "accountType": "SAVINGS",
        "status": "APPROVED",
        "createdAt": "<ISO8601>",
        "approvedAt": "<ISO8601>"
      }
      """
```

**驗收標準**:
- ✅ 通過所有驗證（BR-001, BR-002, BR-003）
- ✅ 產生正確格式的帳號（BR-004）
- ✅ 帳號格式: `004 + yyyyMMdd + 4位序號`
- ✅ 回傳完整的申請資訊
- ✅ 相容 Legacy 成功格式 `OK:<account>`

---

## Scenario 5: SMS 通知不阻斷開戶流程（ADR-003）

**標籤**: `@regression` `@adr-003`  
**對應**: [ADR-003 Domain Event 驅動通知](architecture-decision-record.md#adr-003-domain-event-驅動通知event-driven-notification)

```gherkin
  @regression @adr-003
  Scenario: SMS Gateway 不可用時開戶仍應成功
    Given 客戶 "C111222333" 尚未開立帳戶
    And   KYC 驗證結果為 "PASS"
    And   SMS Gateway 暫時不可用（HTTP 503）
    When  客戶提交開戶申請
      """
      {
        "nationalId": "C111222333",
        "phoneNumber": "0934567890",
        "accountType": "SAVINGS"
      }
      """
    Then  系統應回應 HTTP 201 Created
    And   回應應包含帳號
    And   申請狀態應為 "APPROVED"
    And   Kafka topic "simbank.domain.events" 應有一筆 AccountOpened Event
    And   Event 應包含以下欄位
      """
      {
        "eventType": "AccountOpened",
        "eventId": "<UUID>",
        "applicationId": "<UUID>",
        "nationalId": "C111222333",
        "accountNumber": "<generated>",
        "phoneNumber": "0934567890",
        "occurredAt": "<ISO8601>"
      }
      """
    And   系統日誌應記錄 "SMS notification will be sent asynchronously"
```

**驗收標準**:
- ✅ 開戶成功不依賴 SMS 發送成功
- ✅ 產生 [`AccountOpened`](domain-model.md#accountopened) Domain Event
- ✅ Event 發布到 Kafka topic `simbank.domain.events`
- ✅ 通知由獨立服務非同步處理
- ✅ 修復 Legacy 靜默失敗問題

---

## Scenario 6: Domain Tests 不啟動 Spring Context（ADR-001）

**標籤**: `@regression` `@adr-001`  
**對應**: [ADR-001 六角形架構](architecture-decision-record.md#adr-001-六角形架構hexagonal-architecture)

```gherkin
  @regression @adr-001
  Scenario: Domain Layer 測試應快速執行且無 Infrastructure 依賴
    Given Domain Layer 的所有測試類別
    And   測試路徑為 "src/test/java/com/simbank/onboarding/domain/"
    When  執行 Maven 測試指令
      """
      mvn test -Dtest="**/domain/**Test" -q
      """
    Then  所有測試應通過
    And   執行時間應小於 5 秒
    And   測試類別不應包含 @SpringBootTest 註解
    And   測試應使用 Mockito 或 Test Doubles
    And   不應啟動任何外部服務（資料庫、Kafka、HTTP Server）
    
    When  執行依賴掃描指令
      """
      grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
        src/main/java/com/simbank/onboarding/domain/ | wc -l
      """
    Then  掃描結果應為 0
    And   Domain Layer 不應包含任何 Infrastructure 依賴
```

**驗收標準**:
- ✅ Domain Tests 執行時間 < 5 秒
- ✅ 不啟動 Spring Context
- ✅ 不依賴外部服務
- ✅ Domain Layer 零 Infrastructure 依賴
- ✅ 符合六角形架構原則

---

## 測試資料準備

### 有效測試資料

```yaml
valid_applications:
  - nationalId: "A123456789"
    phoneNumber: "0912345678"
    accountType: "SAVINGS"
    expected_account: "004202605040001"
  
  - nationalId: "B234567890"
    phoneNumber: "0923456789"
    accountType: "CHECKING"
    expected_account: "004202605040002"
```

### 無效測試資料

```yaml
invalid_applications:
  - nationalId: "12345"           # 長度不足
    error: "身分證字號必須為 10 碼"
  
  - nationalId: "ABCDEFGHIJK"     # 長度過長
    error: "身分證字號必須為 10 碼"
  
  - nationalId: null              # Null 值
    error: "身分證字號不可為 null"
```

---

## 測試執行策略

### Smoke Tests（冒煙測試）

**標籤**: `@smoke`  
**執行頻率**: 每次 Commit  
**執行時間**: < 30 秒

```bash
mvn test -Dtest=CucumberRunner -Dcucumber.filter.tags="@smoke" -q
```

**涵蓋場景**:
- Scenario 2: 重複開戶拒絕
- Scenario 3: KYC 驗證失敗
- Scenario 4: 成功開戶

### Regression Tests（回歸測試）

**標籤**: `@regression`  
**執行頻率**: 每次 Pull Request  
**執行時間**: < 2 分鐘

```bash
mvn test -Dtest=CucumberRunner -Dcucumber.filter.tags="@regression" -q
```

**涵蓋場景**:
- Scenario 1: 身分證字號格式驗證
- Scenario 5: SMS 通知不阻斷
- Scenario 6: Domain Tests 效能

### 完整測試套件

**執行頻率**: 每日 Nightly Build  
**執行時間**: < 5 分鐘

```bash
mvn test -Dtest=CucumberRunner -q
```

---

## 測試環境配置

### Test Containers

使用 Testcontainers 提供隔離的測試環境：

```yaml
services:
  postgres:
    image: postgres:15-alpine
    environment:
      POSTGRES_DB: simbank_test
      POSTGRES_USER: test
      POSTGRES_PASSWORD: test
  
  kafka:
    image: confluentinc/cp-kafka:7.5.0
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
  
  wiremock:
    image: wiremock/wiremock:3.0.0
    volumes:
      - ./wiremock/mappings:/home/wiremock/mappings
```

### WireMock Stubs

模擬 KYC API 回應：

```json
{
  "request": {
    "method": "POST",
    "url": "/kyc/verify",
    "bodyPatterns": [
      { "matchesJsonPath": "$.nationalId" }
    ]
  },
  "response": {
    "status": 200,
    "jsonBody": {
      "status": "PASS",
      "verifiedAt": "2026-05-04T10:00:00Z"
    }
  }
}
```

---

## 覆蓋率目標

### 整體覆蓋率

| 層級 | 目標 | 實際 | 狀態 |
|------|------|------|------|
| Domain Layer | 90% | TBD | 🟡 待實作 |
| Application Layer | 80% | TBD | 🟡 待實作 |
| Infrastructure Layer | 70% | TBD | 🟡 待實作 |
| **整體** | **80%** | **0%** | 🔴 待實作 |

### 驗收門檻（來自 [`validate-all.sh`](../scripts/validate-all.sh)）

```bash
mvn jacoco:check -q
```

**門檻設定**:
- Line Coverage: ≥ 80%
- Branch Coverage: ≥ 70%
- Complexity Coverage: ≥ 70%

---

## 商業規則追溯矩陣

| 規則 ID | 規則描述 | Scenario | Domain 元件 | 測試類別 |
|---------|----------|----------|-------------|----------|
| BR-001 | 身分證字號格式驗證 | Scenario 1 | [`NationalId`](domain-model.md#nationalid-br-001) | `NationalIdTest` |
| BR-002 | 重複開戶檢查 | Scenario 2 | [`DuplicateCheckService`](domain-model.md#duplicatecheckservice) | `DuplicateCheckServiceTest` |
| BR-003 | KYC 外部驗證 | Scenario 3 | [`KycVerificationPort`](domain-model.md#kycverificationport) | `KycVerificationPortTest` |
| BR-004 | 帳號格式生成規則 | Scenario 4 | [`AccountNumber`](domain-model.md#accountnumber-br-004) | `AccountNumberTest` |

---

## 總結

這 6 個 BDD Scenario 涵蓋：

1. ✅ **商業規則**: BR-001 ~ BR-004 完整覆蓋
2. ✅ **ADR 驗收**: ADR-001（架構）、ADR-003（通知）
3. ✅ **正常流程**: 成功開戶（Scenario 4）
4. ✅ **異常流程**: 格式錯誤、重複開戶、KYC 失敗
5. ✅ **非功能需求**: 效能（< 5 秒）、可靠性（SMS 不阻斷）
6. ✅ **Legacy 相容**: 錯誤代碼 `ERR_*` 與 `OK:<account>`

**下一步**: 在 STEP 3 (Code Mode) 實作這些 Scenario 為 Cucumber Feature 檔案