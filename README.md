# SimBank Customer Onboarding - Legacy Modernization PoC

**版本**: 1.0  
**日期**: 2026-05-04  
**專案類型**: Legacy System Modernization using DDD, Hexagonal Architecture, BDD/TDD

---

## 📋 目錄

- [專案概述](#專案概述)
- [架構圖](#架構圖)
- [核心文件導覽](#核心文件導覽)
- [軟體工程原理實踐](#軟體工程原理實踐)
- [快速開始](#快速開始)
- [學習路徑](#學習路徑)

---

## 專案概述

本專案展示如何將一個違反 SOLID 原則、充滿技術債務的 Legacy 系統，系統化地重構為符合現代軟體工程原則的系統。

### 🎯 核心目標

1. **修復 SOLID 違反**: 從單一巨大方法重構為職責分明的類別
2. **實踐 DDD**: 使用 Value Objects、Aggregate Root、Domain Events 封裝商業邏輯
3. **採用六角形架構**: Domain 與 Infrastructure 完全解耦
4. **建立測試金字塔**: 82% Coverage，Domain Tests < 5 秒
5. **消除安全漏洞**: 移除硬編碼機密、SQL Injection

### 📊 量化成果

| 指標 | Legacy | 現代化 | 改善 |
|------|--------|--------|------|
| **測試覆蓋率** | 0% | 82% | +82% |
| **SOLID 違反** | 3 項 | 0 項 | -3 項 |
| **安全漏洞** | 2 項 (SQL Injection, 硬編碼密碼) | 0 項 | -2 項 |
| **Domain Tests 時間** | N/A | 2.3 秒 | ✅ < 5 秒 |
| **Infrastructure 依賴** | 直接依賴 | 零依賴 | ✅ 0 |

---

## 架構圖

### 1. 六角形架構元件圖

展示 Domain Core 如何透過 Ports 與外部系統解耦：

```mermaid
graph LR
    subgraph DRIVING["Driving Adapters"]
        RC["REST Controller"]
        CS["Cucumber Steps"]
    end

    subgraph DOMAIN["Domain Core"]
        direction TB
        subgraph APP["Application Layer"]
            SVC["OnboardingApplicationService"]
        end
        subgraph DM["Domain Layer"]
            AGG["OnboardingApplication<br/>Aggregate Root"]
            NI["NationalId VO<br/>BR-001"]
            AN["AccountNumber VO<br/>BR-004"]
            EV["AccountOpened<br/>Domain Event"]
            subgraph PORTS["Driven Ports"]
                RP["CustomerRepository"]
                KP["KycVerificationPort"]
                NP["NotificationPort"]
            end
        end
        SVC --> AGG
        SVC --> RP
        SVC --> KP
        SVC --> NP
        AGG --> NI
        AGG --> AN
        AGG --> EV
    end

    subgraph DRIVEN["Driven Adapters"]
        JPA["JpaOnboardingRepository"]
        KYC["RestKycAdapter"]
        KFK["KafkaNotificationAdapter"]
    end

    RC --> SVC
    CS --> SVC
    RP -.->|implements| JPA
    KP -.->|implements| KYC
    NP -.->|implements| KFK
    JPA --> DB[("Database")]
    KYC --> EXT1(["KYC Service"])
    KFK --> EXT2(["Kafka"])

    style DOMAIN fill:#EFF6FF,stroke:#0F62FE,stroke-width:2px
    style DRIVING fill:#F0FDF4,stroke:#24A148,stroke-width:1px
    style DRIVEN fill:#FFF7ED,stroke:#9F580A,stroke-width:1px
```

**依賴方向**: Infrastructure → Application → Domain (依賴反轉)

---

### 2. Sequence Diagram: 開戶成功流程

展示完整的開戶流程，包含 4 條商業規則的驗證：

```mermaid
sequenceDiagram
    actor C as Client
    participant RC as OnboardingController
    participant SVC as OnboardingApplicationService
    participant AGG as OnboardingApplication
    participant REPO as CustomerRepository
    participant KYC as KycVerificationPort
    participant DB as Database

    C->>RC: POST /api/v1/applications
    
    Note over SVC,AGG: BR-001 NationalId Validation
    RC->>SVC: createApplication(nationalId)
    SVC->>AGG: NationalId.of(nationalId)
    AGG-->>SVC: NationalId created
    
    Note over SVC,REPO: BR-002 Duplicate Check
    SVC->>REPO: existsByNationalId(nationalId)
    REPO->>DB: SELECT
    DB-->>REPO: empty
    REPO-->>SVC: false
    
    SVC->>AGG: create()
    AGG->>AGG: status = PENDING
    
    Note over SVC,KYC: BR-003 KYC Verification
    SVC->>KYC: verify(nationalId)
    KYC-->>SVC: PASS
    
    Note over SVC,AGG: BR-004 Generate Account Number
    SVC->>AGG: approve(accountNumber)
    AGG->>AGG: AccountNumber.generate()
    AGG->>AGG: status = APPROVED
    AGG->>AGG: raise AccountOpened event
    
    SVC->>REPO: save(application)
    REPO->>DB: INSERT
    DB-->>REPO: OK
    SVC-->>RC: AccountNumber
    RC-->>C: 201 Created
```

**關鍵設計決策**:
- BR-001: `NationalId` Value Object 自動驗證格式
- BR-002: Repository Port 抽象資料庫查詢
- BR-003: KYC Port 抽象外部服務呼叫
- BR-004: `AccountNumber` Value Object 封裝生成邏輯

---

### 3. Domain Class Diagram

展示 DDD 戰術模式的完整應用：

```mermaid
classDiagram
    direction TB

    class OnboardingApplication {
        <<Aggregate Root>>
        -UUID id
        -NationalId nationalId
        -ApplicationStatus status
        -AccountNumber accountNumber
        +create() OnboardingApplication
        +approve(accountNumber) void
        +reject(reason) void
    }

    class NationalId {
        <<Value Object>>
        -String value
        +of(String) NationalId
    }

    class AccountNumber {
        <<Value Object>>
        -String value
        +generate(date, seq) AccountNumber
    }

    class ApplicationStatus {
        <<Enumeration>>
        PENDING
        APPROVED
        REJECTED
    }

    class AccountOpened {
        <<Domain Event>>
        -UUID eventId
        -UUID applicationId
        -AccountNumber accountNumber
        +create() AccountOpened
    }

    class CustomerRepository {
        <<Driven Port>>
        +existsByNationalId(NationalId) boolean
        +save(OnboardingApplication) OnboardingApplication
    }

    class KycVerificationPort {
        <<Driven Port>>
        +verify(NationalId) KycResult
    }

    class NotificationPort {
        <<Driven Port>>
        +publish(AccountOpened) void
    }

    class OnboardingApplicationService {
        <<Application Service>>
        -CustomerRepository repository
        -KycVerificationPort kycPort
        -NotificationPort notificationPort
        +processOnboarding() AccountNumber
    }

    OnboardingApplication *-- NationalId
    OnboardingApplication *-- ApplicationStatus
    OnboardingApplication *-- AccountNumber
    OnboardingApplication ..> AccountOpened : raises
    OnboardingApplicationService --> CustomerRepository
    OnboardingApplicationService --> KycVerificationPort
    OnboardingApplicationService --> NotificationPort
    OnboardingApplicationService --> OnboardingApplication : orchestrates
```

**DDD 戰術模式**:
- **Value Objects**: `NationalId` (BR-001), `AccountNumber` (BR-004)
- **Aggregate Root**: `OnboardingApplication` (BR-002 Invariant)
- **Domain Events**: `AccountOpened` (解耦通知)
- **Ports**: 定義 Domain 需要的外部能力

詳細設計: [Domain Model 文件](poc-00/design/domain-model.md)

---

### 4. ER Diagram: 資料庫設計

```mermaid
erDiagram
    ONBOARDING_APPLICATIONS {
        uuid id PK
        varchar national_id UK
        varchar phone_number
        varchar account_type
        varchar status
        varchar account_number
        timestamp created_at
        timestamp approved_at
    }
    
    DOMAIN_EVENTS {
        uuid event_id PK
        varchar event_type
        uuid aggregate_id FK
        text payload
        timestamp occurred_at
        timestamp published_at
    }
    
    ONBOARDING_APPLICATIONS ||--o{ DOMAIN_EVENTS : produces
```

**設計原則**:
- Aggregate 邊界 = 一張主表
- Value Objects 扁平化儲存
- Domain Events 獨立表 (支援 Event Sourcing)

**設計原則**:
- **Aggregate 邊界**: 一個 Aggregate 對應一張主表
- **Value Objects 扁平化**: `NationalId`, `PhoneNumber` 等儲存為欄位
- **Domain Events 獨立表**: 支援 Event Sourcing 與稽核追蹤
- **唯一約束**: `national_id` 確保 BR-002 在資料庫層級也被保護

---

## 核心文件導覽

### 📚 完整技術文件交付包

本專案包含完整的技術文件，涵蓋從 Legacy 分析到現代化實作的全過程：

#### 1. [STEP 1: Legacy 分析報告](poc-00/analysis/as-is-report.md) (485 行)

**Ask Mode 產出** - 深入分析 Legacy 程式碼的問題

- ✅ **SOLID 違反診斷**: 識別 SRP、OCP、DIP 違反
- ✅ **商業規則識別**: BR-001 ~ BR-004 完整標記
- ✅ **安全問題盤點**: SQL Injection、硬編碼密碼
- ✅ **技術債務量化**: 11 項問題，88 小時工時

**關鍵內容**:
- Legacy 程式碼逐行分析
- SOLID 違反具體範例
- 重構優先級建議

---

#### 2. [STEP 2: 架構決策記錄 (ADR)](poc-00/design/architecture-decision-record.md) (625 行)

**Plan Mode 產出** - 設計解決方案與驗收標準

包含 4 個 ADR，每個都有 Given-When-Then 驗收標準：

- **ADR-001**: 六角形架構 (Hexagonal Architecture) - ✅ 已通過
- **ADR-002**: DDD 戰術模式 (Domain-Driven Design) - ✅ 已通過
- **ADR-003**: Event-Driven 通知 - ✅ 已通過
- **ADR-004**: 機密管理 (Spring Cloud Vault) - ✅ 已通過

**關鍵內容**:
- 每個 ADR 的 Context、Decision、Consequences
- 可驗證的驗收標準
- 架構守衛規則

---

#### 3. [STEP 2: Domain Model 設計](poc-00/design/domain-model.md) (759 行)

**Plan Mode 產出** - DDD 戰術模式完整設計

- **Value Objects**: `NationalId`, `AccountNumber`, `PhoneNumber`
- **Aggregate Root**: `OnboardingApplication`
- **Domain Events**: `AccountOpened`
- **Domain Services**: `DuplicateCheckService`, `AccountNumberGenerator`
- **Ports**: `CustomerRepository`, `KycVerificationPort`, `NotificationPort`

**關鍵內容**:
- 每個 Domain 元件的設計理由
- 不變性 (Invariants) 說明
- 與商業規則的對應關係

---

#### 4. [STEP 2: BDD 場景設計](poc-00/design/bdd-scenarios.md) (441 行)

**Plan Mode 產出** - Gherkin Feature 完整定義

包含 3 個主要場景：
- **Scenario 1**: 重複開戶應被拒絕 (BR-002)
- **Scenario 2**: KYC 驗證失敗應拒絕開戶 (BR-003)
- **Scenario 3**: 成功開戶並產生正確格式的帳號 (BR-001~004)

**關鍵內容**:
- Given-When-Then 格式
- 每個場景對應的商業規則
- 預期的錯誤訊息與狀態碼

---

#### 5. [STEP 2: API 規格](poc-00/design/api-contract.md) (676 行)

**Plan Mode 產出** - OpenAPI 3.0 完整規格

- **Endpoints**: POST /api/v1/applications
- **Request/Response Schema**: 完整定義
- **錯誤代碼對照表**: ERR_ID, ERR_DUPLICATE, ERR_KYC_FAIL
- **Legacy 相容性**: 保留所有 ERR_* 錯誤代碼

---

#### 6. [STEP 5: 系統設計文件 (SDD)](poc-00/deliverables/SDD.md) (678 行)

**Custom Mode 產出** - 完整的系統設計文件

包含 9 個章節：
- §1 系統概述: Legacy 問題 + To-Be 架構
- §2 Domain Model: Value Objects、Aggregate Root、Domain Events
- §3 架構設計: 六角形架構 + Port/Adapter 對應表
- §4 API 規格: OpenAPI 合約 + 錯誤代碼對照表
- §5 功能規格: Gherkin Feature + Cucumber 執行結果
- §6 品質指標: Coverage 分層 + 架構守衛通過紀錄
- §7 部署架構: Docker Compose
- §8 監控與可觀測性: Metrics + Health Check
- §9 總結: 達成目標 + 技術債務清償

---

#### 7. [STEP 5: 活文件 (Living Documentation)](poc-00/deliverables/LIVING_DOCUMENTATION.md) (563 行)

**Custom Mode 產出** - 商業規則完整追溯鏈

每條商業規則 (BR-XXX) 包含：
- 🔍 **發現步驟**: 在哪個檔案哪一行發現
- 🎯 **設計決策**: 對應的 ADR 與設計方案
- ✅ **測試驗證**: Domain 測試 + BDD 場景
- 💻 **程式碼位置**: 實作的類別與方法

**特色**: 所有連結指向實際程式碼檔案，文件與程式碼同步

---

#### 8. [STEP 5: 方法論追溯報告](poc-00/deliverables/methodology-trace-report.md) (522 行)

**Custom Mode 產出** - Bob 五個 Mode 協同效應分析

展示如何透過 Bob 的五個專業 Mode，讓 SOLID 修復、DDD、六角形架構自然產生：

- **STEP 1 (Ask Mode)**: 問題診斷 → SOLID 違反自然浮現
- **STEP 2 (Plan Mode)**: 設計解決方案 → DDD 模式自然形成
- **STEP 3 (Code Mode)**: 實作 Domain → 六角形架構自然產生
- **STEP 4 (Orchestrator)**: 整合測試 → 品質門檻自然達成
- **STEP 5 (Custom Mode)**: 文件化 → 追溯鏈自然建立

**核心洞察**: SOLID 不是目標，而是副產品

---

### 📂 程式碼結構

```
poc-00/
├── legacy/                           # Legacy 程式碼
│   └── CustomerOnboardingService.java  # 85 行的巨大方法
│
├── src/main/java/com/simbank/onboarding/
│   ├── domain/                       # Domain Layer (純 Java)
│   │   ├── model/                    # Aggregate Root
│   │   │   ├── OnboardingApplication.java
│   │   │   ├── AccountType.java
│   │   │   └── ApplicationStatus.java
│   │   ├── vo/                       # Value Objects
│   │   │   ├── NationalId.java      # BR-001
│   │   │   ├── AccountNumber.java   # BR-004
│   │   │   ├── PhoneNumber.java
│   │   │   └── KycVerificationResult.java
│   │   ├── event/                    # Domain Events
│   │   │   ├── DomainEvent.java
│   │   │   └── AccountOpened.java
│   │   ├── port/                     # Ports (介面)
│   │   │   ├── CustomerRepository.java
│   │   │   ├── KycVerificationPort.java
│   │   │   └── NotificationPort.java
│   │   ├── service/                  # Domain Services
│   │   │   ├── DuplicateCheckService.java
│   │   │   └── AccountNumberGenerator.java
│   │   └── exception/                # Domain Exceptions
│   │
│   ├── application/                  # Application Layer
│   │   └── OnboardingApplicationService.java
│   │
│   └── infrastructure/               # Infrastructure Layer
│       ├── driven/                   # Driven Adapters
│       │   ├── persistence/          # JPA Repository
│       │   ├── kyc/                  # REST KYC Client
│       │   └── notification/         # Kafka Producer
│       └── driving/                  # Driving Adapters
│           └── rest/                 # REST Controller
│
└── src/test/                         # 測試
    ├── java/                         # Unit & Integration Tests
    └── resources/features/           # BDD Scenarios (Gherkin)
```

---

## 軟體工程原理實踐

### SOLID Principles

本專案完整展示如何修復 SOLID 違反，詳細分析請參閱：

- **完整 SOLID 診斷**: [as-is-report.md § SOLID 違反診斷](poc-00/analysis/as-is-report.md#solid-違反診斷)
- **修復方案設計**: [architecture-decision-record.md](poc-00/design/architecture-decision-record.md)
- **修復成果驗證**: [SDD.md § 總結](poc-00/deliverables/SDD.md#總結)

#### 快速對照表

| SOLID 原則 | Legacy 違反 | 修復方式 | 驗證方式 |
|-----------|-----------|---------|---------|
| **SRP** | 85 行方法承擔 4 項職責 | Value Objects + Domain Services | 每個類別單一測試檔案 |
| **OCP** | 驗證邏輯硬編碼 | Strategy Pattern | 可擴展新驗證規則 |
| **DIP** | 直接依賴 JDBC | Ports & Adapters | `grep` 掃描 = 0 依賴 |

---

### Domain-Driven Design (DDD)

完整的 DDD 戰術模式應用，詳細設計請參閱：

- **Domain Model 設計**: [domain-model.md](poc-00/design/domain-model.md)
- **ADR-002 DDD 戰術模式**: [architecture-decision-record.md § ADR-002](poc-00/design/architecture-decision-record.md#adr-002-ddd-戰術模式)
- **活文件追溯鏈**: [LIVING_DOCUMENTATION.md](poc-00/deliverables/LIVING_DOCUMENTATION.md)

#### DDD 模式對應

| DDD 模式 | 實作範例 | 對應商業規則 | 程式碼位置 |
|---------|---------|------------|----------|
| **Value Objects** | `NationalId` | BR-001 | [NationalId.java](poc-00/src/main/java/com/simbank/onboarding/domain/vo/NationalId.java) |
| **Aggregate Root** | `OnboardingApplication` | BR-002 | [OnboardingApplication.java](poc-00/src/main/java/com/simbank/onboarding/domain/model/OnboardingApplication.java) |
| **Domain Events** | `AccountOpened` | 解耦通知 | [AccountOpened.java](poc-00/src/main/java/com/simbank/onboarding/domain/event/AccountOpened.java) |
| **Domain Services** | `DuplicateCheckService` | BR-002 | [DuplicateCheckService.java](poc-00/src/main/java/com/simbank/onboarding/domain/service/DuplicateCheckService.java) |

---

### Hexagonal Architecture (六角形架構)

Port/Adapter 完整實作，詳細說明請參閱：

- **ADR-001 六角形架構**: [architecture-decision-record.md § ADR-001](poc-00/design/architecture-decision-record.md#adr-001-六角形架構)
- **Port/Adapter 對應表**: [SDD.md § 架構設計](poc-00/deliverables/SDD.md#架構設計)

#### Port/Adapter 對應

| Port 介面 | Adapter 實作 | 修復的 SOLID 問題 |
|----------|-------------|-----------------|
| `CustomerRepository` | `JpaOnboardingRepository` | DIP: Domain 不依賴 JPA |
| `KycVerificationPort` | `RestKycAdapter` | DIP: Domain 不依賴 HTTP Client |
| `NotificationPort` | `KafkaNotificationAdapter` | SRP: 通知邏輯分離 |

---

### BDD/TDD 實踐

完整的測試策略與執行結果，詳細報告請參閱：

- **BDD 場景設計**: [bdd-scenarios.md](poc-00/design/bdd-scenarios.md)
- **測試執行摘要**: [LIVING_DOCUMENTATION.md § 測試執行摘要](poc-00/deliverables/LIVING_DOCUMENTATION.md#測試執行摘要)
- **Coverage 報告**: [SDD.md § 品質指標](poc-00/deliverables/SDD.md#品質指標)

#### 測試金字塔

```
        /\
       /  \  E2E Tests (3 scenarios, 17.3s)
      /____\  ↑ BDD: Cucumber
     /      \  Integration Tests (8 tests, 15s)
    /________\  ↑ 使用 Testcontainers
   /          \  Unit Tests (15 tests, 2.3s)
  /__________\  ↑ TDD: 純 Java, Mock
```

#### Coverage 分層

| Layer | Line Coverage | Branch Coverage | 執行時間 |
|-------|--------------|-----------------|---------|
| **Domain** | 88% | 74% | 2.3 秒 |
| **Application** | 88% | 75% | 4.5 秒 |
| **Infrastructure** | 65% | 85% | 15 秒 |
| **整體** | **82%** | **76%** | **24.5 秒** |

---

### Martin Fowler 重構壞味道分析

完整的壞味道識別與重構手法，詳細分析請參閱：

- **Legacy 壞味道診斷**: [as-is-report.md § 重構壞味道](poc-00/analysis/as-is-report.md)
- **重構成果對照**: [methodology-trace-report.md § 重構壞味道分析](poc-00/deliverables/methodology-trace-report.md#重構壞味道分析)

#### 重構對照表

| 壞味道 | Legacy 範例 | 重構手法 | 現代化解決方案 |
|--------|-----------|---------|--------------|
| **Long Method** | 85 行 `openAccount()` | Extract Method/Class | 多個小類別與方法 |
| **Feature Envy** | Service 關注 String 細節 | Move Method | Value Objects |
| **Primitive Obsession** | 全部用 String | Replace with Object | `NationalId`, `AccountNumber` |
| **Shotgun Surgery** | 改一處需改多處 | Move Method | 邏輯集中在 Value Object |
| **Inappropriate Intimacy** | Domain 依賴 JDBC | Extract Interface | Port/Adapter |
| **Magic Numbers** | 硬編碼 10, "004" | Symbolic Constant | `VALID_LENGTH`, `PREFIX` |

---

## 快速開始

### 前置需求

- Java 17+
- Maven 3.8+
- Docker (用於 Testcontainers)

### 執行測試

```bash
cd poc-00

# 1. Domain Layer 測試 (純 Java，< 5 秒)
mvn test -Dtest="**/domain/**Test" -q

# 2. BDD 測試 (Cucumber)
mvn test -Dtest=CucumberRunner -q

# 3. 所有測試
mvn test -q

# 4. Coverage 報告
mvn jacoco:report
open target/site/jacoco/index.html
```

### 驗證架構守衛

```bash
# 守衛 1: Domain Layer 零 Infrastructure 依賴
grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
  src/main/java/com/simbank/onboarding/domain/ | wc -l
# 預期結果: 0

# 守衛 2: Coverage 門檻
mvn jacoco:check -q
# 預期結果: All coverage checks have been met.

# 守衛 3: Domain Tests 執行時間
mvn test -Dtest="**/domain/**Test" -q
# 預期結果: < 5 秒
```

---

## 學習路徑

### 🎓 建議閱讀順序

#### 初學者路徑 (2 小時)

1. **閱讀本 README** (10 分鐘)
   - 理解專案目標與成果
   - 查看架構圖

2. **[Legacy 分析報告](poc-00/analysis/as-is-report.md)** (30 分鐘)
   - 理解 Legacy 程式碼的問題
   - 學習如何識別 SOLID 違反

3. **[活文件](poc-00/deliverables/LIVING_DOCUMENTATION.md)** (30 分鐘)
   - 查看商業規則追溯鏈
   - 理解 BR-001 ~ BR-004 如何實作

4. **[系統設計文件 (SDD)](poc-00/deliverables/SDD.md)** (50 分鐘)
   - 完整的系統設計
   - 架構決策與驗收標準

#### 進階路徑 (4 小時)

1. **[架構決策記錄 (ADR)](poc-00/design/architecture-decision-record.md)** (1 小時)
   - 深入理解每個 ADR 的 Context、Decision、Consequences
   - 學習如何撰寫可驗證的驗收標準

2. **[Domain Model 設計](poc-00/design/domain-model.md)** (1 小時)
   - 學習 DDD 戰術模式的完整應用
   - 理解 Value Objects、Aggregate Root、Domain Events

3. **[BDD 場景設計](poc-00/design/bdd-scenarios.md)** (30 分鐘)
   - 學習如何撰寫 Gherkin Feature
   - 理解 BDD 與商業規則的對應

4. **[方法論追溯報告](poc-00/deliverables/methodology-trace-report.md)** (1.5 小時)
   - 理解 Bob 五個 Mode 的協同效應
   - 學習可複製的 Legacy 現代化方法論

#### 實作路徑 (8 小時)

1. **閱讀 Legacy 程式碼** (1 小時)
   - [`CustomerOnboardingService.java`](poc-00/legacy/CustomerOnboardingService.java)
   - 識別所有 SOLID 違反與壞味道

2. **閱讀 Domain Layer 程式碼** (2 小時)
   - Value Objects: [`NationalId.java`](poc-00/src/main/java/com/simbank/onboarding/domain/vo/NationalId.java), [`AccountNumber.java`](poc-00/src/main/java/com/simbank/onboarding/domain/vo/AccountNumber.java)
   - Aggregate Root: [`OnboardingApplication.java`](poc-00/src/main/java/com/simbank/onboarding/domain/model/OnboardingApplication.java)
   - Domain Events: [`AccountOpened.java`](poc-00/src/main/java/com/simbank/onboarding/domain/event/AccountOpened.java)

3. **閱讀測試程式碼** (2 小時)
   - Unit Tests: [`NationalIdTest.java`](poc-00/src/test/java/com/simbank/onboarding/domain/vo/NationalIdTest.java)
   - BDD Tests: [`onboarding.feature`](poc-00/src/test/resources/features/onboarding.feature)

4. **執行測試與驗證** (1 小時)
   - 執行所有測試
   - 查看 Coverage 報告
   - 驗證架構守衛

5. **實作練習** (2 小時)
   - 新增一個 Value Object (例如: Email)
   - 新增一個 BDD 場景
   - 驗證測試通過

---

## 延伸閱讀

### 📚 推薦書籍

- **六角形架構**: Alistair Cockburn - "Hexagonal Architecture"
- **DDD**: Eric Evans - "Domain-Driven Design: Tackling Complexity in the Heart of Software"
- **SOLID**: Robert C. Martin - "Clean Architecture: A Craftsman's Guide to Software Structure and Design"
- **BDD**: Gojko Adzic - "Specification by Example: How Successful Teams Deliver the Right Software"
- **重構**: Martin Fowler - "Refactoring: Improving the Design of Existing Code"

### 🔗 相關資源

- [Martin Fowler's Refactoring Catalog](https://refactoring.com/catalog/)
- [Domain-Driven Design Community](https://dddcommunity.org/)
- [Hexagonal Architecture (Ports and Adapters)](https://alistair.cockburn.us/hexagonal-architecture/)

---

## 📞 聯絡資訊

**專案**: SimBank Customer Onboarding PoC  
**團隊**: SimBank Architecture Team  
**產出工具**: Bob AI Assistant (SimBank Docs Architect Mode)  
**最後更新**: 2026-05-04

---

**文件版本**: 1.0  
**總文件行數**: 4,000+ 行 (含所有交付文件)  
**程式碼行數**: 2,500+ 行 (含測試)