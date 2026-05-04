# SimBank PoC-00 — 架構圖集 v2
> 對應 E2E v7：4 條業務規則，精簡 Domain Model，SOLID 修復說明軸
> 格式：Mermaid（支援 GitHub / GitLab / VSCode 直接渲染）

---

## 目錄

1. [SOLID 問題診斷圖](#1-solid-問題診斷圖)
2. [六角形架構元件圖](#2-六角形架構元件圖)
3. [Domain 類別圖](#3-domain-類別圖)
4. [ER 圖](#4-er-圖)
5. [循序圖：開戶成功路徑](#5-循序圖開戶成功路徑)
6. [循序圖：Domain Event 驅動通知](#6-循序圖domain-event-驅動通知)
7. [循序圖：KYC 驗證失敗](#7-循序圖kyc-驗證失敗)
8. [狀態圖：OnboardingApplication 生命週期](#8-狀態圖)
9. [Bob 五步驟流程圖](#9-bob-五步驟流程圖)
10. [CI/CD Pipeline 流程圖](#10-cicd-pipeline-流程圖)

---

## 1. SOLID 問題診斷圖

```mermaid
graph TD
    subgraph LEGACY["Legacy：CustomerOnboardingService.java（違反 SOLID）"]
        M["openAccount()\n一個方法做四件事\n🔴 SRP 違反"]
        M --> V["① 輸入驗證\nif length != 10"]
        M --> D["② DB 直連查詢\nJDBC + SQL 字串拼接\n🔴 DIP 違反"]
        M --> K["③ KYC API 直呼叫\n無 timeout\n🔴 DIP 違反"]
        M --> N["④ SMS 直呼叫\ncatch Exception ignored\n🟠 SRP 違反"]
    end

    subgraph FIX["修復：六角形架構 + DDD"]
        VO["NationalId Value Object\n✅ SRP：驗證邏輯封裝"]
        REPO["CustomerRepository Port\n✅ DIP：DB 抽象為介面"]
        KPORT["KycVerificationPort\n✅ DIP：KYC 抽象為介面"]
        EVENT["AccountOpened Domain Event\n✅ SRP：通知解耦為副作用"]
    end

    V -.->|"Ask 識別 → Plan 設計"| VO
    D -.->|"Ask 識別 → Plan 設計"| REPO
    K -.->|"Ask 識別 → Plan 設計"| KPORT
    N -.->|"Ask 識別 → Plan 設計"| EVENT

    style LEGACY fill:#FEF2F2,stroke:#C0392B,stroke-width:2px
    style FIX fill:#F0FDF4,stroke:#24A148,stroke-width:2px
```

---

## 2. 六角形架構元件圖

```mermaid
graph LR
    subgraph DRIVING["Driving Adapters"]
        RC["REST Controller"]
        CS["Cucumber Steps"]
        KC["Kafka Consumer"]
    end

    subgraph DOMAIN["Domain Core"]
        direction TB
        subgraph APP["Application Layer"]
            SVC["OnboardingApplicationService"]
        end
        subgraph DM["Domain Layer（純 Java）"]
            AGG["OnboardingApplication\nAggregate Root（BR-002 Invariant）"]
            NI["NationalId VO（BR-001）"]
            AN["AccountNumber VO（BR-004）"]
            EV["AccountOpened\nDomain Event"]
            subgraph PORTS["Driven Ports（interface）"]
                RP["CustomerRepository"]
                KP["KycVerificationPort"]
                NP["NotificationPort"]
            end
        end
        SVC --> AGG & RP & KP & NP
        AGG --> NI & AN
        AGG -->|"發布"| EV
    end

    subgraph DRIVEN["Driven Adapters"]
        JPA["JpaOnboardingRepository"]
        KYC["RestKycAdapter\n（Resilience4j CB）"]
        KFK["KafkaNotificationAdapter"]
    end

    RC & CS & KC -->|"Driving Port"| SVC
    RP -.->|"implements"| JPA
    KP -.->|"implements"| KYC
    NP -.->|"implements"| KFK
    JPA --> DB[("Oracle DB")]
    KYC --> EXT1(["KYC Service"])
    KFK --> EXT2(["Kafka Broker"])

    style DOMAIN fill:#EFF6FF,stroke:#0F62FE,stroke-width:2px
    style DRIVING fill:#F0FDF4,stroke:#24A148,stroke-width:1px
    style DRIVEN fill:#FFF7ED,stroke:#9F580A,stroke-width:1px
    style PORTS fill:#F8F0FF,stroke:#A56EFE,stroke-dasharray:5
```

**依賴方向（單向）**：Infrastructure → Application → Domain

---

## 3. Domain 類別圖

```mermaid
classDiagram
    direction TB

    class OnboardingApplication {
        <<Aggregate Root>>
        -ApplicationId applicationId
        -NationalId nationalId
        -ApplicationStatus status
        -AccountNumber accountNumber
        -List~DomainEvent~ domainEvents
        +submit(CustomerRepository) void
        +verifyKyc(KycResult) void
        +openAccount(dateStr, seq) void
    }

    class NationalId {
        <<Value Object, Java Record>>
        -String value
        +of(String) NationalId$
    }

    class AccountNumber {
        <<Value Object, Java Record>>
        -String value
        +generate(dateStr, seq) AccountNumber$
        +getMasked() String
    }

    class ApplicationStatus {
        <<Enumeration>>
        SUBMITTED
        KYC_IN_PROGRESS
        KYC_VERIFIED
        KYC_FAILED
        ACCOUNT_OPENED
    }

    class AccountOpened {
        <<Domain Event, Java Record>>
        -ApplicationId applicationId
        -AccountNumber accountNumber
        -Instant occurredAt
    }

    class DomainException {
        <<Abstract>>
        -String errorCode
    }

    class InvalidNationalIdException
    class DuplicateOnboardingException

    class CustomerRepository {
        <<Driven Port>>
        +findByNationalId(NationalId) Optional
        +save(OnboardingApplication) OnboardingApplication
    }

    class KycVerificationPort {
        <<Driven Port>>
        +verify(NationalId) KycResult
    }

    class NotificationPort {
        <<Driven Port>>
        +send(AccountOpened) void
    }

    class OnboardingApplicationService {
        <<Application Service>>
        -CustomerRepository repository
        -KycVerificationPort kycPort
        -NotificationPort notificationPort
        +createApplication(String) ApplicationResult
        +processKyc(ApplicationId) ApplicationResult
    }

    OnboardingApplication *-- NationalId
    OnboardingApplication *-- ApplicationStatus
    OnboardingApplication *-- "0..1" AccountNumber
    OnboardingApplication ..> AccountOpened : raises
    InvalidNationalIdException --|> DomainException
    DuplicateOnboardingException --|> DomainException
    OnboardingApplicationService --> CustomerRepository
    OnboardingApplicationService --> KycVerificationPort
    OnboardingApplicationService --> NotificationPort
    OnboardingApplicationService --> OnboardingApplication : orchestrates
```

---

## 4. ER 圖

```mermaid
erDiagram
    ONBOARDING_APPLICATIONS {
        varchar application_id PK
        varchar national_id UK "10碼，BR-001+BR-002"
        varchar status "狀態機"
        varchar account_number "004+yyyyMMdd+seq，BR-004"
        timestamp submitted_at
        timestamp account_opened_at "nullable"
        int version "Optimistic Lock"
    }

    CUSTOMERS {
        varchar customer_id PK
        varchar national_id UK
        varchar name
    }

    ACCOUNTS {
        varchar account_id PK
        varchar account_number UK
        varchar customer_id FK
        varchar status "ACTIVE/FROZEN"
        decimal balance
        varchar currency "預設TWD"
    }

    OUTBOX_EVENTS {
        varchar event_id PK
        varchar aggregate_id "申請ID"
        varchar event_type "AccountOpened/..."
        varchar status "PENDING/PUBLISHED/FAILED"
        jsonb payload
        int retry_count
        timestamp published_at "nullable"
    }

    ONBOARDING_APPLICATIONS ||--o| CUSTOMERS : "成功後建立"
    CUSTOMERS ||--|{ ACCOUNTS : "擁有"
    ONBOARDING_APPLICATIONS ||--|{ OUTBOX_EVENTS : "發布 Domain Event"
```

---

## 5. 循序圖：開戶成功路徑

```mermaid
sequenceDiagram
    actor C as 客戶端
    participant RC as OnboardingController
    participant SVC as OnboardingApplicationService
    participant AGG as OnboardingApplication
    participant REPO as JpaOnboardingRepository
    participant KYC as RestKycAdapter
    participant DB as Oracle DB
    participant KYCSVC as KYC Service

    C->>RC: POST /api/v1/onboarding/applications {nationalId}

    Note over SVC,AGG: BR-001：NationalId.of() Value Object 驗證
    RC->>SVC: createApplication(nationalId)
    SVC->>AGG: NationalId.of(nationalId)
    AGG-->>SVC: ✅ NationalId 建立

    Note over SVC,REPO: BR-002：Domain Invariant 檢查
    SVC->>REPO: findByNationalId(nationalId)
    REPO->>DB: SELECT（PreparedStatement，防 SQL Injection）
    DB-->>REPO: empty
    REPO-->>SVC: Optional.empty()

    SVC->>AGG: .submit(repo)
    AGG->>AGG: 狀態：SUBMITTED

    Note over SVC,KYC: BR-003：KYC 透過 Port
    SVC->>KYC: verify(nationalId)
    KYC->>KYCSVC: POST /kyc/verify（含 Timeout）
    KYCSVC-->>KYC: {result:"PASS"}
    KYC-->>SVC: KycResult.PASS
    SVC->>AGG: verifyKyc(PASS)
    AGG->>AGG: 狀態：KYC_VERIFIED

    Note over SVC,AGG: BR-004：AccountNumber Value Object 生成
    SVC->>AGG: openAccount(dateStr, seq)
    AGG->>AGG: AccountNumber.generate()
    AGG->>AGG: 狀態：ACCOUNT_OPENED
    AGG->>AGG: raiseEvent(AccountOpened)

    SVC->>REPO: save(application)
    REPO->>DB: INSERT applications + INSERT outbox_events（同 Transaction）
    DB-->>REPO: OK
    SVC-->>RC: ApplicationResult{accountNumber}
    RC-->>C: 201 Created {accountNumber:"0042026050300001"}
```

---

## 6. 循序圖：Domain Event 驅動通知

```mermaid
sequenceDiagram
    participant SVC as OnboardingApplicationService
    participant REPO as JpaOnboardingRepository
    participant POLL as Outbox Poller
    participant KAFKA as Kafka Broker
    participant NS as Notification Service
    participant SMS as SMS Gateway

    Note over SVC: 主流程完成，201 已回傳給客戶

    POLL->>REPO: SELECT WHERE status='PENDING'
    REPO-->>POLL: [AccountOpened event]
    POLL->>KAFKA: publish simbank.domain.events
    KAFKA->>NS: AccountOpened{accountNumber,...}
    NS->>SMS: POST /sms/send

    alt SMS 成功
        SMS-->>NS: ✅ 200 OK
    else SMS 失敗
        SMS-->>NS: ❌ 503
        NS->>NS: 記錄 WARN 日誌（不再靜默）
        Note over NS: 指數退避重試 → DLQ
    end

    Note over SVC: SRP 修復：通知失敗不影響主流程
```

---

## 7. 循序圖：KYC 驗證失敗

```mermaid
sequenceDiagram
    actor C as 客戶端
    participant SVC as OnboardingApplicationService
    participant KYC as RestKycAdapter
    participant CB as Resilience4j CB
    participant KYCSVC as KYC Service

    Note over SVC: BR-001、BR-002 已通過

    SVC->>KYC: verify(nationalId)
    KYC->>CB: 透過 Circuit Breaker

    alt CB CLOSED
        CB->>KYCSVC: POST /kyc/verify（Timeout=5s）
        KYCSVC-->>CB: {result:"FAIL"}
        KYC-->>SVC: KycResult.FAIL
        SVC-->>C: 422 {code:"ERR_KYC_FAIL"}

    else CB OPEN（熔斷）
        CB-->>KYC: CallNotPermittedException
        SVC-->>C: 503 {code:"ERR_KYC_UNAVAILABLE"}
        Note over C: 稍後重試
    end
```

---

## 8. 狀態圖

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED : submit()\n① NationalId.of() BR-001\n② Invariant 檢查 BR-002

    SUBMITTED --> KYC_IN_PROGRESS : KycVerificationPort BR-003

    KYC_IN_PROGRESS --> KYC_VERIFIED : verifyKyc(PASS)
    KYC_IN_PROGRESS --> KYC_FAILED : verifyKyc(FAIL)

    KYC_VERIFIED --> ACCOUNT_OPENED : openAccount()\nAccountNumber.generate() BR-004\nraiseEvent(AccountOpened)

    KYC_FAILED --> [*] : 申請終止
    ACCOUNT_OPENED --> [*] : 流程完成

    note right of ACCOUNT_OPENED
        AccountOpened Event 已發布
        Kafka → Notification Service
        SMS（非同步，SRP 修復）
    end note
```

---

## 9. Bob 五步驟流程圖

```mermaid
flowchart TD
    START(["`Legacy 程式碼
    無測試，違反 SOLID`"])

    subgraph S1["STEP 1：Ask Mode /ask"]
        A["讀取 Legacy，不修改檔案\n→ SRP/DIP 診斷\n→ BR-001~004 業務規則"]
        A3[/"as-is-report.md"/]
    end

    subgraph S2["STEP 2：Plan Mode /plan"]
        B["ADR × 4（每個說明修復哪個 SOLID 問題）\n→ ADR 驗收標準 = Gherkin"]
        B3[/"ADR + onboarding.feature"/]
    end

    subgraph S3["STEP 3：Code Mode /code\nLiterate Coding"]
        C["自然語言 → 分層骨架\nDomain Layer（純 Java）\n測試骨架同步產出"]
        C3[/"mvn compile ✅ / mvn test ❌\nTDD Red Phase"/]
    end

    subgraph S4["STEP 4：Orchestrator Mode /orchestrator"]
        D["6 子任務，由內而外\n完成條件 = 測試通過"]
        D3[/"全部測試 ✅ GREEN\nSOLID 修復確認"/]
    end

    subgraph S5["STEP 5：Custom Mode\n（Docs Architect）"]
        E["UI 建立的 Custom Mode\nSimBank Docs Architect"]
        E3[/"SDD + 活文件 + 追溯報告"/]
    end

    START --> S1
    A --> A3
    A3 -->|"SOLID 問題 = ADR 動機\nBR = Gherkin 種子"| S2
    B --> B3
    B3 -->|"ADR 驗收 = Gherkin\nPort 定義 = 測試契約"| S3
    C --> C3
    C3 -->|"Red Phase 等待實作"| S4
    D --> D3
    D3 -->|"Cucumber Report = 文件"| S5
    E --> E3
    E3 --> END(["`SOLID 修復完成
    BR 100% 可追溯`"])

    style S1 fill:#E0F7FA,stroke:#009D9A
    style S2 fill:#EFF6FF,stroke:#0050E6
    style S3 fill:#EFF6FF,stroke:#0F62FE
    style S4 fill:#F5F0FF,stroke:#A56EFE
    style S5 fill:#FFF7ED,stroke:#9F580A
```

---

## 10. CI/CD Pipeline 流程圖

```mermaid
flowchart LR
    subgraph S1["Stage 1\nDomain Fast Tests\n< 30 秒"]
        D1["Domain Unit Tests\n純 Java，無 Spring\nBR-001 NationalId\nBR-002 Aggregate Invariant"]
        D2["ArchUnit\nDomain 無 Infrastructure 依賴\n（DIP 修復驗證）"]
        D1 --> D2
    end

    subgraph S2["Stage 2\nApplication + BDD Smoke\n< 3 分鐘"]
        A1["Application Service Tests\nMockitoExtension"]
        A2["BDD @smoke\nBR-002/003/004"]
        A1 --> A2
    end

    subgraph S3["Stage 3\nInfrastructure + Regression\n< 10 分鐘"]
        I1["@DataJpaTest"]
        I2["WireMock Contract Test"]
        I3["EmbeddedKafka\nAccountOpened Event"]
        I4["BDD @regression\nBR-001 + ADR-003 SMS"]
        I1 --> I2 --> I3 --> I4
    end

    subgraph S4["Stage 4\nQuality Gate"]
        Q1["JaCoCo\nDomain ≥ 85%\nApp ≥ 80%"]
        Q2["Cucumber Report\nArtifact"]
        Q1 --> Q2
    end

    P(["git push"]) --> S1
    S1 -->|"✅"| S2
    S1 -->|"❌"| F1(["停止"])
    S2 -->|"✅ PR"| S3
    S2 -->|"❌"| F2(["停止"])
    S3 -->|"✅ merge"| S4
    S3 -->|"❌"| F3(["禁止 merge"])
    S4 -->|"✅"| OK(["部署 Staging"])
    S4 -->|"❌"| F4(["Coverage 不足"])

    style S1 fill:#E0F7FA,stroke:#009D9A,stroke-width:2px
    style S2 fill:#EFF6FF,stroke:#0F62FE,stroke-width:2px
    style S3 fill:#FFF7ED,stroke:#9F580A,stroke-width:2px
    style S4 fill:#F0FDF4,stroke:#24A148,stroke-width:2px
```

---

## BR + SOLID 修復對應索引

| | BR-001 | BR-002 | BR-003 | BR-004 | SMS |
|--|--------|--------|--------|--------|-----|
| **SOLID** | SRP | SRP+DIP | DIP | SRP | SRP |
| **DDD 修復** | NationalId VO | Aggregate Invariant | KycPort | AccountNumber VO | AccountOpened Event |
| **出現圖表** | 1,3,5,8 | 1,3,5,8 | 3,5,7 | 3,5 | 1,3,6 |

---

> v2.0 | 2026-05-03 | 對應 IBM_Bob_POC00_E2E_v7.md | SimBank（虛構）
