# Architecture Decision Records (ADR)

**專案**: SimBank Customer Onboarding Modernization  
**日期**: 2026-05-04  
**狀態**: Proposed  
**相關文件**: [`as-is-report.md`](../analysis/as-is-report.md), [`domain-model.md`](domain-model.md)

---

## ADR-001: 六角形架構（Hexagonal Architecture）

### 背景 (Context)

Legacy [`CustomerOnboardingService.java`](../legacy/CustomerOnboardingService.java) 嚴重違反依賴反轉原則（DIP）：

1. **直接依賴 JDBC 實作**: 使用 `DriverManager.getConnection()` 硬編碼資料庫連線
2. **直接依賴外部 API**: `callKycApi()` 和 `callSmsApi()` 無介面抽象
3. **硬編碼基礎設施細節**: DB URL、KYC URL 寫死在程式碼中
4. **零可測試性**: 無法 Mock 依賴，無法撰寫單元測試

**影響**:
- Domain Layer 測試需要啟動真實資料庫和外部服務
- 無法在 5 秒內完成 Domain Tests（違反 [`validate-all.sh`](../scripts/validate-all.sh) 要求）
- 變更基礎設施實作需要修改業務邏輯程式碼

### 決策 (Decision)

採用**六角形架構**（Ports and Adapters），將 Domain Core 與 Infrastructure 完全解耦：

```
┌─────────────────────────────────────────────────────────┐
│                   Application Layer                     │
│              OnboardingApplicationService               │
│                  (Use Case Orchestration)               │
│                           │                             │
│                           ▼ depends on                  │
└─────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────┐
│                     Domain Layer                        │
│                    (Core Business Logic)                │
│  ┌─────────────────────────────────────────────────┐   │
│  │  Aggregate Root: OnboardingApplication          │   │
│  │  Value Objects: NationalId, AccountNumber       │   │
│  │  Domain Events: AccountOpened                   │   │
│  └─────────────────────────────────────────────────┘   │
│  ┌─────────────────────────────────────────────────┐   │
│  │  Driven Ports (Interfaces) ← Domain 定義介面    │   │
│  │  • CustomerRepository                           │   │
│  │  • KycVerificationPort                          │   │
│  │  • NotificationPort                             │   │
│  └─────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────┘
                            ▲
                            │ implements (依賴反轉)
                            │
┌─────────────────────────────────────────────────────────┐
│                 Infrastructure Layer                    │
│              (依賴 Domain Layer 的 Ports)                │
│  ┌─────────────────────────────────────────────────┐   │
│  │  Adapters (實作 Domain Ports)                   │   │
│  │  • JdbcCustomerRepositoryAdapter                │   │
│  │    implements CustomerRepository                │   │
│  │  • HttpKycVerificationAdapter                   │   │
│  │    implements KycVerificationPort               │   │
│  │  • KafkaNotificationAdapter                     │   │
│  │    implements NotificationPort                  │   │
│  └─────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────┘
```

#### Driven Ports 定義

**CustomerRepository**
```java
public interface CustomerRepository {
    Optional<Customer> findByNationalId(NationalId nationalId);
    Customer save(Customer customer);
}
```

**KycVerificationPort**
```java
public interface KycVerificationPort {
    KycVerificationResult verify(NationalId nationalId);
}
```

**NotificationPort**
```java
public interface NotificationPort {
    void send(AccountOpenedEvent event);  // Fire-and-forget
}
```

### 理由 (Rationale)

1. **DIP 合規**: Domain Layer 只依賴介面，不依賴具體實作
2. **可測試性**: 可使用 Test Doubles（Mock/Stub）進行快速單元測試
3. **可替換性**: 可輕易替換 JDBC → JPA、HTTP → gRPC、SMS → Email
4. **效能門檻**: Domain Tests 不需啟動 Spring Context，可在 5 秒內完成

### 驗收標準 (Acceptance Criteria)

#### Scenario 1: Domain Layer 零 Infrastructure 依賴

```gherkin
Given Domain Layer 的所有 Java 類別
  And 路徑為 src/main/java/com/simbank/onboarding/domain/
When  執行依賴掃描指令
  """
  grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
    src/main/java/com/simbank/onboarding/domain/ | wc -l
  """
Then  掃描結果應為 0
  And Domain Layer 不應包含任何 Infrastructure 套件的 import
```

#### Scenario 2: Domain Tests 不啟動 Spring Context

```gherkin
Given Domain Layer 的所有測試類別
  And 測試路徑為 src/test/java/com/simbank/onboarding/domain/
When  執行 Maven 測試指令
  """
  mvn test -Dtest="**/domain/**Test" -q
  """
Then  測試應全部通過
  And 執行時間應小於 5 秒
  And 測試類別不應包含 @SpringBootTest 註解
  And 測試應使用 Mockito 或 Test Doubles
```

#### Scenario 3: Ports 可被不同 Adapters 實作

```gherkin
Given CustomerRepository Port 介面
When  實作 JdbcCustomerRepositoryAdapter
  And 實作 JpaCustomerRepositoryAdapter
Then  兩個 Adapter 應可互換使用
  And Domain Layer 程式碼不需修改
  And 只需變更 Spring Configuration
```

### 後果 (Consequences)

**正面影響**:
- ✅ Domain Tests 執行時間從 N/A → < 5 秒
- ✅ 測試覆蓋率可達 80%+（目前 0%）
- ✅ 符合 SOLID 原則（特別是 DIP）
- ✅ 支援 TDD 開發流程

**負面影響**:
- ⚠️ 需要額外定義 Port 介面（增加程式碼量）
- ⚠️ 開發人員需理解六角形架構概念
- ⚠️ 初期設定較複雜（需配置依賴注入）

**風險緩解**:
- 提供 Port 介面範本與最佳實踐文件
- 進行團隊培訓與 Code Review
- 使用 Spring Boot Starter 簡化配置

---

## ADR-002: DDD 戰術模式（Domain-Driven Design Tactical Patterns）

### 背景 (Context)

Legacy `openAccount()` 方法違反單一職責原則（SRP），將四項職責混在一起：

1. **輸入驗證**: 身分證字號格式檢查（BR-001）
2. **重複性檢查**: 資料庫查詢（BR-002）
3. **外部驗證**: KYC API 呼叫（BR-003）
4. **帳號開立 + 通知**: 資料庫寫入 + SMS 發送（BR-004）

**問題**:
- 變更任一職責都會影響整個方法
- 無法獨立測試各項職責
- 商業規則散落在程序式程式碼中
- 無法擴展新驗證規則（違反 OCP）

### 決策 (Decision)

採用 **DDD 戰術模式** 重構 Domain Layer：

#### 1. Value Objects（值物件）

**NationalId**（封裝 BR-001）
```java
public class NationalId {
    private final String value;
    
    public NationalId(String value) {
        if (value == null || value.length() != 10) {
            throw new InvalidNationalIdException("身分證字號必須為 10 碼");
        }
        // TODO: 實作台灣身分證檢查碼驗證
        this.value = value;
    }
}
```

**AccountNumber**（封裝 BR-004）
```java
public class AccountNumber {
    private final String value;
    
    public static AccountNumber generate(LocalDate date, int sequence) {
        String formatted = String.format("004%s%04d",
            date.format(DateTimeFormatter.ofPattern("yyyyMMdd")),
            sequence
        );
        return new AccountNumber(formatted);
    }
}
```

#### 2. Aggregate Root（聚合根）

**OnboardingApplication**（封裝 BR-002 Invariant）
```java
public class OnboardingApplication {
    private NationalId nationalId;
    private PhoneNumber phoneNumber;
    private AccountType accountType;
    private ApplicationStatus status;
    private List<DomainEvent> domainEvents = new ArrayList<>();
    
    public void approve(AccountNumber accountNumber) {
        if (this.status != ApplicationStatus.PENDING) {
            throw new InvalidStateException("只有待審核申請可被核准");
        }
        this.status = ApplicationStatus.APPROVED;
        this.domainEvents.add(new AccountOpened(nationalId, accountNumber, phoneNumber));
    }
}
```

#### 3. Domain Events（領域事件）

**AccountOpened**（取代直接呼叫 SMS）
```java
public class AccountOpened implements DomainEvent {
    private final NationalId nationalId;
    private final AccountNumber accountNumber;
    private final PhoneNumber phoneNumber;
    private final Instant occurredAt;
    
    // Event 發布後由 Infrastructure Layer 處理通知
}
```

### 理由 (Rationale)

1. **SRP 合規**: 每個類別只有一個變更理由
2. **封裝商業規則**: BR-001~BR-004 明確對應到程式碼結構
3. **不變性保證**: Value Objects 為 immutable，執行緒安全
4. **可測試性**: 每個元件可獨立測試
5. **可追溯性**: 商業規則識別碼可追溯到程式碼

### 驗收標準 (Acceptance Criteria)

#### Scenario 1: NationalId 格式驗證（BR-001）

```gherkin
Given 一個無效的身分證字號 "12345"
When  嘗試建立 NationalId 物件
  """
  new NationalId("12345")
  """
Then  應拋出 InvalidNationalIdException
  And 例外訊息應為 "身分證字號必須為 10 碼"
  And 此驗證不需要任何 Repository 或外部服務
  And 測試執行時間應小於 10 毫秒
```

#### Scenario 2: OnboardingApplication Invariant（BR-002）

```gherkin
Given 一個已核准的開戶申請
  And 申請狀態為 APPROVED
When  嘗試再次核准該申請
  """
  application.approve(accountNumber)
  """
Then  應拋出 InvalidStateException
  And 例外訊息應為 "只有待審核申請可被核准"
  And 此驗證為 Domain Logic，不依賴資料庫
```

#### Scenario 3: AccountOpened Event 發布（BR-004）

```gherkin
Given 一個待審核的開戶申請
When  核准該申請
  """
  application.approve(accountNumber)
  """
Then  應產生一個 AccountOpened Domain Event
  And Event 應包含 nationalId, accountNumber, phoneNumber
  And Event 應包含 occurredAt 時間戳記
  And Event 尚未發送通知（由 Infrastructure Layer 處理）
```

### 後果 (Consequences)

**正面影響**:
- ✅ 商業規則明確封裝在 Domain Objects 中
- ✅ 符合 SOLID 原則（SRP, OCP）
- ✅ 支援 Ubiquitous Language（統一語言）
- ✅ 易於撰寫單元測試

**負面影響**:
- ⚠️ 需要學習 DDD 概念
- ⚠️ 初期設計需要更多思考時間
- ⚠️ 可能過度設計簡單場景

**風險緩解**:
- 提供 DDD 培訓與範例程式碼
- 從核心 Aggregate 開始，逐步擴展
- 定期 Code Review 確保設計品質

---

## ADR-003: Domain Event 驅動通知（Event-Driven Notification）

### 背景 (Context)

Legacy 程式碼中 SMS 通知失敗被靜默吞掉：

```java
try {
    callSmsApi(phone, "帳號 " + accountNumber + " 已開立");
} catch (Exception ignored) {
    // 失敗完全靜默，維運無法察覺
}
```

**問題**:
1. **靜默失敗**: 客戶沒收到簡訊，但系統認為開戶成功
2. **阻塞業務流程**: SMS 失敗會影響開戶交易
3. **無重試機制**: 暫時性網路問題導致永久失敗
4. **無監控**: 維運團隊無法察覺通知系統異常

### 決策 (Decision)

採用 **Domain Event 驅動架構**，將通知從同步改為非同步：

```
┌─────────────────────────────────────────────────────────┐
│              Domain Layer (同步)                        │
│  OnboardingApplication.approve()                        │
│    → 產生 AccountOpened Event                           │
│    → 回傳成功                                           │
└─────────────────────────────────────────────────────────┘
                            │
                            ▼ (非同步)
┌─────────────────────────────────────────────────────────┐
│         Infrastructure Layer (Event Handler)            │
│  AccountOpenedEventHandler                              │
│    → 發布到 Kafka Topic: simbank.domain.events         │
└─────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────┐
│            Notification Service (Consumer)              │
│  • 從 Kafka 消費 AccountOpened Event                    │
│  • 呼叫 SMS Gateway                                     │
│  • 失敗時自動重試（Exponential Backoff）                │
│  • 記錄失敗到 Dead Letter Queue                         │
└─────────────────────────────────────────────────────────┘
```

#### 實作策略

1. **Domain Layer**: 產生 `AccountOpened` Event，不關心如何發送
2. **Infrastructure Layer**: 監聽 Event，發布到 Kafka
3. **Notification Service**: 獨立服務，消費 Kafka 訊息並發送通知

### 理由 (Rationale)

1. **業務流程不阻塞**: 開戶成功不依賴 SMS 發送成功
2. **可靠性提升**: Kafka 提供持久化與重試機制
3. **可監控性**: 可追蹤 Event 發布與消費狀態
4. **可擴展性**: 未來可新增 Email、Push Notification 等通知管道
5. **符合 DDD**: Domain Event 是 DDD 的核心模式

### 驗收標準 (Acceptance Criteria)

#### Scenario 1: SMS Gateway 不可用時開戶仍成功

```gherkin
Given SMS Gateway 暫時不可用
  And 一個有效的開戶申請
When  執行開戶流程
  """
  POST /api/v1/applications
  {
    "nationalId": "A123456789",
    "phoneNumber": "0912345678",
    "accountType": "SAVINGS"
  }
  """
Then  開戶應成功回傳 HTTP 201
  And 回應應包含 accountNumber
  And Kafka topic "simbank.domain.events" 應有一筆 AccountOpened Event
  And Event 應包含 nationalId, accountNumber, phoneNumber
```

#### Scenario 2: Event 發布失敗時應記錄錯誤

```gherkin
Given Kafka Broker 暫時不可用
  And 一個有效的開戶申請
When  執行開戶流程並核准
Then  開戶應成功（資料已寫入資料庫）
  And 應記錄 ERROR 等級日誌
  And 日誌應包含 "Failed to publish AccountOpened event"
  And 應觸發監控告警
```

#### Scenario 3: Notification Service 重試機制

```gherkin
Given Notification Service 正在消費 AccountOpened Event
  And SMS Gateway 第一次呼叫失敗（HTTP 503）
When  重試機制啟動
Then  應使用 Exponential Backoff 重試
  And 重試間隔應為 1s, 2s, 4s, 8s, 16s
  And 最多重試 5 次
  And 5 次失敗後應移至 Dead Letter Queue
  And 應發送告警通知維運團隊
```

### 後果 (Consequences)

**正面影響**:
- ✅ 開戶流程不受通知系統影響
- ✅ 通知失敗可重試，提升成功率
- ✅ 可監控 Event 流轉狀態
- ✅ 易於新增其他通知管道

**負面影響**:
- ⚠️ 架構複雜度增加（需維護 Kafka）
- ⚠️ 最終一致性（客戶可能延遲收到簡訊）
- ⚠️ 需要額外的監控與告警機制

**風險緩解**:
- 使用 Managed Kafka Service（如 Confluent Cloud）
- 設定合理的 SLA（如 95% 在 1 分鐘內送達）
- 建立完整的監控儀表板

---

## ADR-004: 機密管理（Secret Management with Spring Cloud Vault）

### 背景 (Context)

Legacy 程式碼將機密硬編碼在原始碼中：

```java
private static final String DB_URL  = "jdbc:oracle:thin:@10.0.0.7:1521:PROD";
private static final String DB_PASS = "Pr0d@2015!";
private static final String KYC_URL = "http://10.0.0.5:8080/kyc/verify";
```

**安全風險**:
1. **機密外洩**: Git 歷史記錄永久保留密碼
2. **權限管理困難**: 所有有 Git 權限的人都能看到生產環境密碼
3. **無法輪替**: 變更密碼需要重新編譯與部署
4. **環境混淆**: 無法針對 Dev/Staging/Prod 使用不同配置

### 決策 (Decision)

採用 **Spring Cloud Vault** 進行機密管理：

```
┌─────────────────────────────────────────────────────────┐
│              Application Startup                        │
│  Spring Boot Application                                │
│    → 從環境變數讀取 Vault Token                         │
│    → 連線到 Vault Server                                │
│    → 動態載入機密                                       │
└─────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────┐
│              HashiCorp Vault                            │
│  secret/simbank/onboarding/prod                         │
│    ├── database.url                                     │
│    ├── database.username                                │
│    ├── database.password                                │
│    ├── kyc.api.url                                      │
│    └── kyc.api.key                                      │
└─────────────────────────────────────────────────────────┘
```

#### 配置範例

**bootstrap.yml**
```yaml
spring:
  cloud:
    vault:
      uri: ${VAULT_URI:http://localhost:8200}
      token: ${VAULT_TOKEN}
      kv:
        enabled: true
        backend: secret
        profile-separator: '/'
        application-name: simbank/onboarding
```

**application.yml**（無機密）
```yaml
spring:
  datasource:
    url: ${database.url}
    username: ${database.username}
    password: ${database.password}
  
kyc:
  api:
    url: ${kyc.api.url}
    key: ${kyc.api.key}
```

### 理由 (Rationale)

1. **零機密簽入**: 原始碼與配置檔不包含任何機密
2. **集中管理**: 所有機密統一存放在 Vault
3. **動態注入**: 應用程式啟動時動態載入機密
4. **權限控制**: 透過 Vault Policy 控制存取權限
5. **稽核追蹤**: Vault 記錄所有機密存取日誌
6. **自動輪替**: 支援機密自動輪替（如資料庫密碼）

### 驗收標準 (Acceptance Criteria)

#### Scenario 1: 原始碼零機密

```gherkin
Given 專案的所有原始碼與配置檔
When  執行機密掃描指令
  """
  git grep -i "password\|secret\|key" -- '*.java' '*.yml' '*.properties'
  """
Then  不應找到任何硬編碼機密
  And 只應找到 ${...} 變數參考
  And 不應找到 IP 位址或 URL
```

#### Scenario 2: 應用程式從 Vault 載入機密

```gherkin
Given Vault Server 正在運行
  And Vault 包含路徑 secret/simbank/onboarding/prod
  And 環境變數 VAULT_TOKEN 已設定
When  啟動 Spring Boot 應用程式
Then  應成功連線到 Vault
  And 應載入 database.url, database.password
  And 應載入 kyc.api.url, kyc.api.key
  And 應用程式日誌應顯示 "Vault configuration loaded"
  And 不應在日誌中顯示機密明文
```

#### Scenario 3: Vault 不可用時應用程式啟動失敗

```gherkin
Given Vault Server 不可用
  And 環境變數 VAULT_TOKEN 已設定
When  嘗試啟動 Spring Boot 應用程式
Then  應用程式應啟動失敗
  And 應顯示錯誤訊息 "Unable to connect to Vault"
  And 應記錄 ERROR 等級日誌
  And 不應使用預設值或硬編碼機密
```

#### Scenario 4: 不同環境使用不同機密

```gherkin
Given Vault 包含以下路徑
  | 環境    | 路徑                                  |
  | dev     | secret/simbank/onboarding/dev         |
  | staging | secret/simbank/onboarding/staging     |
  | prod    | secret/simbank/onboarding/prod        |
When  使用 spring.profiles.active=prod 啟動應用程式
Then  應載入 secret/simbank/onboarding/prod 的機密
  And 不應載入 dev 或 staging 的機密
```

### 後果 (Consequences)

**正面影響**:
- ✅ 消除機密外洩風險
- ✅ 符合安全合規要求（如 PCI-DSS）
- ✅ 支援機密輪替與版本控制
- ✅ 集中管理所有環境的機密

**負面影響**:
- ⚠️ 需要維護 Vault 基礎設施
- ⚠️ 應用程式啟動依賴 Vault 可用性
- ⚠️ 開發環境需要額外設定

**風險緩解**:
- 使用 Managed Vault Service（如 HCP Vault）
- 設定 Vault High Availability
- 提供本地開發用的 Vault Dev Server
- 建立 Vault 不可用時的應急流程

---

## 總結

這四個 ADR 共同構成了 SimBank Customer Onboarding 現代化的架構基礎：

1. **ADR-001**: 建立清晰的分層架構，實現 DIP
2. **ADR-002**: 使用 DDD 戰術模式，實現 SRP 與 OCP
3. **ADR-003**: 採用 Event-Driven 架構，提升可靠性
4. **ADR-004**: 實施機密管理，消除安全風險

這些決策將 Legacy 程式碼的技術債務從 **Critical** 降低至 **Acceptable**，並為未來擴展奠定基礎。

---

**下一步**: 參考 [`domain-model.md`](domain-model.md) 了解 Domain Layer 詳細設計