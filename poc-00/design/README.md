# Design Phase - Customer Onboarding Modernization

**專案**: SimBank Customer Onboarding  
**階段**: STEP 2 - Plan Mode  
**日期**: 2026-05-04  
**狀態**: ✅ Complete

---

## 執行摘要

本設計階段基於 [`as-is-report.md`](../analysis/as-is-report.md) 的分析結果，產出完整的架構設計與驗收標準。

### 主要成果

1. ✅ **4 個 Architecture Decision Records** - 每個包含 Given-When-Then 驗收標準
2. ✅ **Domain Model 設計** - 完整的 DDD 戰術模式設計
3. ✅ **6 個 BDD Scenarios** - 涵蓋 BR-001~BR-004 與 ADR 驗收
4. ✅ **REST API Contract** - 完整的 API 規格定義

---

## 文件結構

```
poc-00/design/
├── README.md                           # 本文件
├── architecture-decision-record.md     # ADR × 4
├── domain-model.md                     # Domain Layer 設計
├── bdd-scenarios.md                    # BDD 測試場景 × 6
├── api-contract.md                     # REST API 規格
└── features/                           # 預留給 .feature 檔案
```

---

## 設計目標

### 修復 Legacy 問題

| 問題 | Legacy | 目標 | ADR |
|------|--------|------|-----|
| DIP 違反 | 🔴 直接依賴 JDBC/HTTP | ✅ 六角形架構 | [ADR-001](architecture-decision-record.md#adr-001-六角形架構hexagonal-architecture) |
| SRP 違反 | 🔴 單一方法混合 4 職責 | ✅ DDD 戰術模式 | [ADR-002](architecture-decision-record.md#adr-002-ddd-戰術模式domain-driven-design-tactical-patterns) |
| SMS 靜默失敗 | 🔴 通知失敗被吞掉 | ✅ Event-Driven | [ADR-003](architecture-decision-record.md#adr-003-domain-event-驅動通知event-driven-notification) |
| 硬編碼機密 | 🔴 密碼寫死程式碼 | ✅ Vault 動態注入 | [ADR-004](architecture-decision-record.md#adr-004-機密管理secret-management-with-spring-cloud-vault) |

### 商業規則追溯

| 規則 | 描述 | Domain 元件 | BDD Scenario |
|------|------|-------------|--------------|
| BR-001 | 身分證字號格式驗證 | [`NationalId`](domain-model.md#nationalid-br-001) | [Scenario 1](bdd-scenarios.md#scenario-1-身分證字號格式驗證br-001) |
| BR-002 | 重複開戶檢查 | [`DuplicateCheckService`](domain-model.md#duplicatecheckservice) | [Scenario 2](bdd-scenarios.md#scenario-2-重複開戶拒絕br-002) |
| BR-003 | KYC 外部驗證 | [`KycVerificationPort`](domain-model.md#kycverificationport) | [Scenario 3](bdd-scenarios.md#scenario-3-kyc-驗證失敗br-003) |
| BR-004 | 帳號格式生成規則 | [`AccountNumber`](domain-model.md#accountnumber-br-004) | [Scenario 4](bdd-scenarios.md#scenario-4-成功開戶br-004) |

---

## 架構設計

### 六角形架構（依賴反轉原則）

```
┌─────────────────────────────────────┐
│       Application Layer             │
│  OnboardingApplicationService       │
│            │                         │
│            ▼ depends on              │
└─────────────────────────────────────┘

┌─────────────────────────────────────┐
│       Domain Layer                  │
│  (零 Infrastructure 依賴)            │
│                                     │
│  • Aggregate: OnboardingApplication │
│  • Value Objects: NationalId,       │
│    AccountNumber                    │
│  • Domain Events: AccountOpened     │
│  • Ports (Interfaces):              │
│    - CustomerRepository             │
│    - KycVerificationPort            │
│    - NotificationPort               │
└─────────────────────────────────────┘
            ▲
            │ implements
            │ (依賴反轉)
            │
┌─────────────────────────────────────┐
│    Infrastructure Layer             │
│  (依賴 Domain Layer 的 Ports)        │
│                                     │
│  • JdbcCustomerRepositoryAdapter    │
│    implements CustomerRepository    │
│  • HttpKycVerificationAdapter       │
│    implements KycVerificationPort   │
│  • KafkaNotificationAdapter         │
│    implements NotificationPort      │
└─────────────────────────────────────┘
```

**關鍵原則**:
- Domain Layer 定義 Port 介面
- Infrastructure Layer 實作 Port 介面（依賴反轉）
- 依賴方向：Infrastructure → Domain（向內依賴）

**驗收標準**:
```bash
grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
  src/main/java/com/simbank/onboarding/domain/ | wc -l
# 預期: 0
```

---

## BDD 驗收測試

### 6 個 Scenario

| # | 標籤 | 測試目標 | 預期結果 |
|---|------|----------|----------|
| 1 | `@regression` `@br-001` | 身分證字號格式驗證 | 拒絕無效格式 |
| 2 | `@smoke` `@br-002` | 重複開戶檢查 | 409 Conflict |
| 3 | `@smoke` `@br-003` | KYC 驗證失敗 | 422 Unprocessable |
| 4 | `@smoke` `@br-001-004` | 成功開戶完整流程 | 201 Created |
| 5 | `@regression` `@adr-003` | SMS 不阻斷業務流程 | 開戶成功 + Event |
| 6 | `@regression` `@adr-001` | Domain Tests 效能 | < 5 秒 |

### 測試執行

**Smoke Tests** (每次 Commit):
```bash
mvn test -Dtest=CucumberRunner -Dcucumber.filter.tags="@smoke" -q
```

**Regression Tests** (每次 Pull Request):
```bash
mvn test -Dtest=CucumberRunner -Dcucumber.filter.tags="@regression" -q
```

---

## REST API 設計

### 核心端點

| 方法 | 端點 | 描述 | 狀態碼 |
|------|------|------|--------|
| POST | `/applications` | 建立開戶申請 | 201, 400, 409, 422 |
| GET | `/applications/{id}` | 查詢申請狀態 | 200, 404 |
| GET | `/applications` | 查詢所有申請 | 200 |

### 錯誤代碼

| 代碼 | HTTP | 說明 | 規則 |
|------|------|------|------|
| `ERR_ID` | 400 | 身分證字號格式錯誤 | BR-001 |
| `ERR_DUPLICATE` | 409 | 重複開戶 | BR-002 |
| `ERR_KYC_FAIL` | 422 | KYC 驗證失敗 | BR-003 |
| `ERR_SYSTEM` | 500 | 系統錯誤 | - |

---

## 設計決策摘要

### ADR-001: 六角形架構
- **問題**: DIP 違反，Domain 直接依賴 JDBC
- **決策**: 定義 Driven Ports 介面，Infrastructure 實作介面
- **驗收**: Domain Tests < 5 秒，零依賴

### ADR-002: DDD 戰術模式
- **問題**: SRP 違反，單一方法混合職責
- **決策**: Value Objects + Aggregate + Events
- **驗收**: 商業規則封裝，可獨立測試

### ADR-003: Event-Driven 通知
- **問題**: SMS 失敗靜默吞掉
- **決策**: Domain Event + Kafka 非同步
- **驗收**: 開戶不依賴 SMS，Event 發布

### ADR-004: 機密管理
- **問題**: 硬編碼密碼
- **決策**: Spring Cloud Vault 動態注入
- **驗收**: 原始碼零機密

---

## 技術債務改善

| 指標 | Legacy | 目標 | 改善 |
|------|--------|------|------|
| 測試覆蓋率 | 0% | 80% | +80% |
| Domain Tests | N/A | < 5s | ✅ |
| SOLID 違反 | 3 項 | 0 項 | ✅ |
| 安全漏洞 | 2 項 | 0 項 | ✅ |

---

## 下一步行動

### STEP 3: Code Mode

1. **實作 Domain Layer**
   - Value Objects, Aggregate Root, Domain Events, Ports

2. **實作 Infrastructure Layer**
   - Adapters: JDBC, HTTP, Kafka（實作 Domain Ports）
   - Configuration: Spring Boot, Vault

3. **實作測試**
   - Domain Unit Tests
   - Integration Tests (Testcontainers)
   - BDD Cucumber Tests

4. **驗證門檻**
   ```bash
   # Domain 零依賴
   grep -rn "org.springframework" src/main/java/.../domain/ | wc -l  # = 0
   
   # Domain Tests 效能
   mvn test -Dtest="**/domain/**Test" -q  # < 5s
   
   # BDD 全綠
   mvn test -Dtest=CucumberRunner -q  # 6/6 passed
   
   # 覆蓋率
   mvn jacoco:check -q  # ≥ 80%
   ```

---

## 參考文件

### 內部文件
- [`as-is-report.md`](../analysis/as-is-report.md)
- [`architecture-decision-record.md`](architecture-decision-record.md)
- [`domain-model.md`](domain-model.md)
- [`bdd-scenarios.md`](bdd-scenarios.md)
- [`api-contract.md`](api-contract.md)
- [`validate-all.sh`](../scripts/validate-all.sh)

---

## 驗收檢查清單

### STEP 2 完成標準

- [x] ADR × 4，每個包含 Given-When-Then 驗收標準
- [x] `domain-model.md` 包含完整 Domain Layer 設計
- [x] `bdd-scenarios.md` 包含 6 個 Scenario
- [x] `api-contract.md` 包含 REST API 規格
- [x] 所有文件交叉引用正確
- [x] 商業規則 BR-001~BR-004 可追溯
- [x] 架構圖正確展示依賴反轉原則

---

**狀態**: ✅ STEP 2 Complete - Ready for STEP 3 (Code Mode)