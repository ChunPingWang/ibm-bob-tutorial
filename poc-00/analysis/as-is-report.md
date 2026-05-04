# As-Is Analysis Report: Customer Onboarding Service

**分析日期**: 2026-05-04  
**分析對象**: `poc-00/legacy/CustomerOnboardingService.java`  
**建置時間**: 2015 年 | Java 8 | 無任何測試覆蓋  
**分析目標**: SOLID 違反診斷 + 商業規則識別 + 架構問題盤點

---

## 執行摘要 (Executive Summary)

此傳統服務展示了典型的單體式設計反模式，將驗證、資料存取、外部整合與通知邏輯全部耦合在單一方法中。主要問題包括：

- **SOLID 原則嚴重違反**：SRP、OCP、DIP 全面失守
- **安全風險**：硬編碼機密、SQL Injection 漏洞
- **穩定性問題**：無 timeout 機制、例外處理不當
- **可測試性為零**：無介面抽象、無依賴注入、無單元測試

**技術債務等級**: 🔴 Critical  
**重構優先級**: P0 (立即處理)

---

## 1. SOLID 原則違反診斷

### 1.1 SRP (Single Responsibility Principle) 違反

**問題描述**:  
`openAccount()` 方法同時承擔四項職責，違反單一職責原則：

```java
public String openAccount(String idNumber, String phone, String accountType) {
    // ① 輸入驗證
    if (idNumber == null || idNumber.length() != 10)
        return "ERR_ID";
    
    // ② 重複性檢查 (資料庫查詢)
    Connection conn = DriverManager.getConnection(...);
    
    // ③ KYC 外部驗證
    String kycResult = callKycApi(idNumber);
    
    // ④ 帳號開立 + 通知
    stmt.execute("INSERT INTO accounts...");
    callSmsApi(phone, "帳號 " + accountNumber + " 已開立");
}
```

**影響**:
- 變更任一職責都會影響整個方法
- 無法獨立測試各項職責
- 違反 Open-Closed Principle (無法擴展新驗證規則)

**修復方向**:
- 抽取 Value Objects: `IdNumber`, `AccountNumber`, `PhoneNumber`
- 抽取 Domain Services: `DuplicateCheckService`, `KycVerificationService`
- 抽取 Domain Events: `AccountOpenedEvent` (取代直接呼叫 SMS)

---

### 1.2 OCP (Open-Closed Principle) 違反

**問題描述**:  
驗證邏輯硬編碼在方法內，無法在不修改程式碼的情況下擴展新規則：

```java
// 無法新增「未成年人需監護人同意」規則
// 無法新增「VIP 客戶快速通道」規則
if (idNumber == null || idNumber.length() != 10)
    return "ERR_ID";
```

**修復方向**:
- 引入 Strategy Pattern: `ValidationStrategy` 介面
- 使用 Chain of Responsibility: `ValidationChain`
- 配置驅動: 從外部配置載入驗證規則

---

### 1.3 LSP (Liskov Substitution Principle) 評估

**狀態**: ⚠️ 不適用 (無繼承結構)  
**備註**: 目前無子類別，但若未來擴展 `PremiumOnboardingService` 繼承此類別，會因為硬編碼邏輯而無法正確替換。

---

### 1.4 ISP (Interface Segregation Principle) 評估

**狀態**: ⚠️ 不適用 (無介面定義)  
**問題**: 完全沒有介面抽象，所有依賴都是具體實作。

**修復方向**:
- 定義細粒度介面: `CustomerRepository`, `KycService`, `NotificationService`
- 避免「胖介面」: 不要建立包含所有方法的 `OnboardingService` 介面

---

### 1.5 DIP (Dependency Inversion Principle) 違反 🔴 Critical

**問題描述**:  
高層業務邏輯直接依賴低層實作細節，完全違反依賴反轉原則：

```java
// 直接依賴 JDBC 實作
Connection conn = DriverManager.getConnection(DB_URL, "app", DB_PASS);

// 直接依賴外部 API 實作
String kycResult = callKycApi(idNumber);  // 無介面抽象

// 硬編碼基礎設施細節
private static final String DB_URL  = "jdbc:oracle:thin:@10.0.0.7:1521:PROD";
private static final String KYC_URL = "http://10.0.0.5:8080/kyc/verify";
```

**違反層級**:
1. **無 Port 介面**: 沒有定義 `CustomerRepository`, `KycVerificationPort`
2. **無 Adapter 分離**: 基礎設施邏輯混在 Domain 層
3. **硬編碼配置**: 連線字串、URL 寫死在程式碼中

**修復方向** (六角形架構):
```
Domain Layer (核心)
├── CustomerOnboardingService (Application Service)
├── Ports (介面定義)
│   ├── CustomerRepository (Driven Port)
│   ├── KycVerificationPort (Driven Port)
│   └── NotificationPort (Driven Port)

Infrastructure Layer (外層)
├── Adapters
│   ├── JdbcCustomerRepository (實作 CustomerRepository)
│   ├── HttpKycAdapter (實作 KycVerificationPort)
│   └── SmsNotificationAdapter (實作 NotificationPort)
```

**驗收標準** (來自 validate-all.sh):
```bash
# Domain Layer 必須零 Infrastructure 依賴
grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
  src/main/java/com/simbank/onboarding/domain/ | wc -l
# 預期結果: 0
```

---

## 2. 商業規則識別 (Business Rules)

### BR-001: 身分證字號格式驗證
**位置**: Line 29-31  
**規則描述**: 身分證字號必須為 10 碼  
**目前實作**:
```java
if (idNumber == null || idNumber.length() != 10)
    return "ERR_ID";
```

**問題**:
- 驗證邏輯過於簡化 (實際台灣身分證有檢查碼規則)
- 錯誤訊息不明確 (無法區分 null 或長度錯誤)
- 無法擴展 (例如：外籍人士統一證號)

**重構建議**:
- 建立 `IdNumber` Value Object
- 實作完整驗證邏輯 (含檢查碼)
- 使用 `Result<IdNumber, ValidationError>` 回傳詳細錯誤

---

### BR-002: 重複開戶檢查
**位置**: Line 33-41  
**規則描述**: 同一身分證字號不可重複開戶  
**目前實作**:
```java
ResultSet rs = stmt.executeQuery(
    "SELECT COUNT(*) FROM customers WHERE id_number='" + idNumber + "'"
);
if (rs.next() && rs.getInt(1) > 0)
    return "ERR_DUPLICATE";
```

**問題**:
- 🔴 **SQL Injection 漏洞**: 字串直接拼接
- 資料庫邏輯洩漏到 Domain 層
- 無法 Mock 測試

**重構建議**:
- 定義 `CustomerRepository.existsByIdNumber(IdNumber)` Port
- 使用 Prepared Statement (在 Adapter 層)
- Domain 層只依賴介面，不知道 SQL 存在

---

### BR-003: KYC 外部驗證
**位置**: Line 43-47  
**規則描述**: 必須通過外部 KYC 系統驗證  
**目前實作**:
```java
String kycResult = callKycApi(idNumber);
if (!"PASS".equals(kycResult))
    return "ERR_KYC_FAIL";
```

**問題**:
- 🟠 **無 Timeout**: KYC 服務無回應時執行緒永久等待
- 無重試機制
- 無降級策略 (KYC 服務掛掉時無法開戶)

**重構建議**:
- 定義 `KycVerificationPort.verify(IdNumber): Result<KycStatus, KycError>`
- 在 Adapter 層實作 Circuit Breaker
- 考慮非同步驗證 + 補償機制

---

### BR-004: 帳號格式生成規則
**位置**: Line 49-51  
**規則描述**: 帳號格式為 `004 + yyyyMMdd + 4位序號`  
**目前實作**:
```java
String accountNumber = "004" + sdf.format(new Date())
    + String.format("%04d", (int)(Math.random() * 10000));
```

**問題**:
- 🟠 **執行緒安全問題**: `SimpleDateFormat` 為 instance 變數
- 序號使用 `Math.random()` 可能重複
- 帳號生成邏輯散落在業務流程中

**重構建議**:
- 建立 `AccountNumber` Value Object
- 使用 `AccountNumberGenerator` Service (注入序號策略)
- 使用 `java.time.LocalDate` 取代 `SimpleDateFormat`

---

## 3. 安全問題盤點

### 3.1 硬編碼機密 🔴 Critical
**位置**: Line 18-20
```java
private static final String DB_URL  = "jdbc:oracle:thin:@10.0.0.7:1521:PROD";
private static final String DB_PASS = "Pr0d@2015!";
private static final String KYC_URL = "http://10.0.0.5:8080/kyc/verify";
```

**風險**:
- 密碼明文存在原始碼中
- 版本控制系統會永久保留歷史記錄
- 無法針對不同環境使用不同配置

**修復方案**:
- 使用環境變數或 Secret Manager
- 配置外部化 (application.yml / Vault)
- 絕不將機密簽入版本控制

---

### 3.2 SQL Injection 漏洞 🔴 Critical
**位置**: Line 37-39, 53-55
```java
"SELECT COUNT(*) FROM customers WHERE id_number='" + idNumber + "'"
"INSERT INTO accounts VALUES ('" + idNumber + "','" + accountNumber + "')"
```

**攻擊範例**:
```java
openAccount("' OR '1'='1", "0912345678", "SAVINGS");
// 產生 SQL: SELECT COUNT(*) FROM customers WHERE id_number='' OR '1'='1'
// 結果: 永遠回傳 ERR_DUPLICATE
```

**修復方案**:
- 使用 Prepared Statement
- 使用 ORM (JPA) 或 Query Builder
- 在 Adapter 層處理，Domain 層不碰 SQL

---

## 4. 穩定性問題

### 4.1 無 Timeout 機制 🟠 High
**位置**: Line 45
```java
String kycResult = callKycApi(idNumber);  // 無 timeout
```

**風險**:
- KYC 服務無回應時，執行緒永久阻塞
- 可能導致執行緒池耗盡
- 影響其他客戶的開戶請求

**修復方案**:
- 設定連線 timeout (例如 3 秒)
- 設定讀取 timeout (例如 5 秒)
- 實作 Circuit Breaker Pattern

---

### 4.2 例外處理不當 🟠 High
**位置**: Line 58-59, 63-66
```java
// 通知失敗被靜默吞掉
try { callSmsApi(phone, "帳號 " + accountNumber + " 已開立"); }
catch (Exception ignored) { /* 失敗完全靜默，維運無法察覺 */ }

// 過寬的例外捕捉
catch (Exception e) {
    e.printStackTrace();  // 無結構化日誌
    return "ERR_SYSTEM";
}
```

**問題**:
1. **通知失敗靜默**: 客戶沒收到簡訊，但系統認為成功
2. **過寬捕捉**: 無法區分不同錯誤類型
3. **無結構化日誌**: `printStackTrace()` 不適合生產環境

**修復方案**:
- 通知改為 Domain Event (非同步處理)
- 使用特定例外類型 (DuplicateCustomerException, KycFailedException)
- 使用結構化日誌框架 (SLF4J + JSON)

---

### 4.3 執行緒安全問題 🟠 Medium
**位置**: Line 23
```java
private SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd");
```

**問題**:
- `SimpleDateFormat` 非執行緒安全
- 多執行緒環境下可能產生錯誤日期
- 可能導致帳號格式錯誤

**修復方案**:
- 使用 `java.time.format.DateTimeFormatter` (執行緒安全)
- 或將 `SimpleDateFormat` 改為 method local variable

---

## 5. 可測試性分析

### 5.1 目前狀態
- ✅ 測試覆蓋率: **0%** (無任何測試)
- ❌ 單元測試: 不可能 (無法 Mock 依賴)
- ❌ 整合測試: 需要真實資料庫 + KYC 服務
- ❌ BDD 測試: 無法撰寫 Given-When-Then

### 5.2 測試障礙
1. **無介面抽象**: 無法使用 Mockito Mock 依賴
2. **硬編碼依賴**: `DriverManager.getConnection()` 無法替換
3. **靜態方法**: 無法注入測試替身
4. **God Method**: 一個方法測試所有情境

### 5.3 重構後測試策略
```
Domain Layer Tests (< 5 秒)
├── IdNumberTest (Value Object 驗證)
├── AccountNumberTest (格式生成邏輯)
├── CustomerOnboardingServiceTest (Mock Ports)
└── DomainEventTest (事件發布邏輯)

Integration Tests
├── JdbcCustomerRepositoryTest (Testcontainers)
├── HttpKycAdapterTest (WireMock)
└── End-to-End Cucumber Tests (6 Scenarios)
```

---

## 6. 架構債務總結

### 6.1 分層架構缺失
```
目前架構 (單層)
┌─────────────────────────────────────┐
│ CustomerOnboardingService           │
│ (業務邏輯 + DB + API + 通知 全混在一起) │
└─────────────────────────────────────┘

目標架構 (六角形)
┌─────────────────────────────────────┐
│         Application Layer           │
│   CustomerOnboardingService         │
├─────────────────────────────────────┤
│          Domain Layer               │
│  ├── Entities: Customer, Account    │
│  ├── Value Objects: IdNumber, ...   │
│  ├── Domain Services                │
│  └── Ports (介面)                    │
├─────────────────────────────────────┤
│       Infrastructure Layer          │
│  ├── JdbcCustomerRepository         │
│  ├── HttpKycAdapter                 │
│  └── SmsNotificationAdapter         │
└─────────────────────────────────────┘
```

### 6.2 技術債務量化
| 類別 | 問題數 | 優先級 | 預估工時 |
|------|--------|--------|----------|
| SOLID 違反 | 3 項 (SRP, OCP, DIP) | P0 | 40 小時 |
| 安全漏洞 | 2 項 (硬編碼, SQL Injection) | P0 | 8 小時 |
| 穩定性問題 | 3 項 (Timeout, 例外, 執行緒) | P1 | 16 小時 |
| 測試覆蓋 | 0% → 80% | P1 | 24 小時 |
| **總計** | **11 項** | - | **88 小時** |

---

## 7. 重構路徑建議

### Phase 1: 安全修復 (P0, 1 週)
1. 移除硬編碼機密 → 環境變數
2. 修復 SQL Injection → Prepared Statement
3. 新增基本日誌與監控

### Phase 2: DIP 修復 (P0, 2 週)
1. 定義 Ports 介面 (CustomerRepository, KycVerificationPort, NotificationPort)
2. 實作 Adapters (JDBC, HTTP, SMS)
3. 依賴注入重構

### Phase 3: SRP 修復 (P1, 2 週)
1. 抽取 Value Objects (IdNumber, AccountNumber, PhoneNumber)
2. 抽取 Domain Services
3. 引入 Domain Events

### Phase 4: 測試建置 (P1, 1 週)
1. Domain Layer 單元測試 (目標 < 5 秒)
2. Integration Tests (Testcontainers)
3. BDD Cucumber Tests (6 Scenarios)

### Phase 5: 文件與交付 (P2, 1 週)
1. Architecture Decision Records (ADR)
2. Living Documentation (BR-001~004 追溯)
3. SDD (Software Design Document)

---

## 8. 驗收標準 (來自 validate-all.sh)

### STEP 1: Ask Mode ✅
- [x] `as-is-report.md` 包含 SOLID 診斷
- [x] 識別 BR-001 ~ BR-004 商業規則

### STEP 2: Plan Mode (待完成)
- [ ] ADR 含 Given-When-Then 驗收標準
- [ ] `onboarding.feature` 包含 6 個 Scenario

### STEP 3: Code Mode (待完成)
- [ ] Domain Layer 零 Infrastructure 依賴
  ```bash
  grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
    src/main/java/com/simbank/onboarding/domain/ | wc -l
  # 預期: 0
  ```

### STEP 4: Orchestrator Mode (待完成)
- [ ] 全部測試通過
- [ ] Domain Tests < 5 秒
- [ ] BDD 全綠
- [ ] Coverage 門禁通過

### STEP 5: Custom Mode (待完成)
- [ ] SDD.md (含 SOLID 修復記錄)
- [ ] LIVING_DOCUMENTATION.md (BR-001~004 追溯鏈)
- [ ] methodology-trace-report.md

---

## 9. 結論

`CustomerOnboardingService.java` 是一個典型的「Big Ball of Mud」反模式範例，展示了：

1. **SOLID 原則全面失守**: 特別是 SRP 和 DIP 的嚴重違反
2. **安全風險**: 硬編碼機密與 SQL Injection 需立即修復
3. **零可測試性**: 無法撰寫單元測試，只能依賴手動測試
4. **技術債務龐大**: 預估需 88 小時進行全面重構

**建議**: 採用六角形架構 + DDD 戰術模式進行重構，優先修復 P0 安全問題，再逐步建立 Domain Layer 與測試覆蓋。

---

**報告產出**: Bob Ask Mode  
**下一步**: 切換至 Plan Mode 產出 ADR 與 BDD Feature 檔案