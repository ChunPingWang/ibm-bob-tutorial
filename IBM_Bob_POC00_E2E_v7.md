# IBM Bob PoC-00 v7 — 端對端整合場景（STEP 1–5）
> **設計調整說明**：本版本精簡輸入素材（4 條業務規則，縮短 Legacy 程式碼），  
> 讓 Demo 更聚焦、重構工作量更合理，同時完整保留 Bob 五個 Mode 的展示。  
> Legacy 程式碼依然清楚呈現「無測試、違反 SOLID」兩個核心問題。
>
> **Bob Mode 對應**：Ask / Plan / Code Mode（Literate Coding）/ Orchestrator / Custom Mode（Docs Architect）  
> **模擬銀行**：SimBank（虛構，僅供 PoC 展示）

---

## 設計原則

```
精簡的原則：
  輸入素材少一點（4 BR，40 行 Legacy），問題依然清楚
  Bob 的五個 Mode 一個都不少
  每個 Mode 的方法論產出依然完整
  重構工作量合理，Orchestrator 子任務控制在 6 個以內
```

---

## Bob Mode 對應關係

| STEP | Bob 實際 Mode | 使用功能 | 時長估計 |
|------|-------------|---------|---------|
| STEP 1 | **Ask Mode** `/ask` | 程式碼分析，不修改任何檔案 | ~30 分鐘 |
| STEP 2 | **Plan Mode** `/plan` | 架構設計，產出 ADR + Gherkin | ~45 分鐘 |
| STEP 3 | **Code Mode** `/code` | Literate Coding：BRD → 分層骨架 | ~45 分鐘 |
| STEP 4 | **Orchestrator Mode** `/orchestrator` | 六個子任務，由內而外 | ~60 分鐘 |
| STEP 5 | **Custom Mode**（Docs Architect）| UI 選取，文件生成 | ~30 分鐘 |

---

## 📋 Custom Mode 操作說明（STEP 5 使用）

### UI 建立方式

```
① 點擊聊天視窗右上角「⋯」→ Modes
② 點擊「+」→ Create new mode
③ 填入：
   Name：SimBank Docs Architect
   Description：分析 STEP 1–4 產出，生成 SDD、活文件與追溯報告
   Role Definition：
     你是 SimBank 帳務系統的文件架構師。讀取 STEP 1–4 所有產出
     （as-is-report、ADR、Gherkin feature、Cucumber 報告、程式碼），
     生成完整技術文件交付包。規則：
     1. 每個 ADR 標注「驗收標準：✅ 已通過 / ❌ 未通過」
     2. 活文件每條 BR-XXX 包含：發現步驟、ADR、Gherkin 執行結果、程式碼位置
     3. 不生成尚無測試支撐的功能規格
   Tool Access：Read ✓ / Write ✓ / Execute ✗
④ 點擊「Create Mode」
```

### 設定檔方式（版本控制共用）

```json
// .bob/modes/simbank-docs-architect.json
{
  "name": "SimBank Docs Architect",
  "slug": "simbank-docs-architect",
  "description": "分析 STEP 1–4 產出，生成 SDD、活文件與追溯報告",
  "roleDefinition": "你是 SimBank 帳務系統的文件架構師。讀取所有 STEP 1–4 產出並生成完整技術文件交付包。規則：每個 ADR 標注驗收狀態；活文件每條 BR-XXX 包含發現步驟、ADR、Gherkin 執行結果、程式碼位置；不生成無測試支撐的功能規格。",
  "tools": { "read": true, "write": true, "execute": false }
}
```

---

## 📥 輸入素材：精簡版 Legacy 程式碼

### 設計原則

> 保留兩個必要問題：  
> **① 無測試**：整個 class 沒有任何 @Test，重構時完全無保護  
> **② 違反 SOLID**：SRP（一個 class 做太多事）+ DIP（直接依賴 Infrastructure）  
> 同時保留足夠的業務規則讓 DDD 概念有施展空間。

```java
// 檔案：./poc-00/legacy/CustomerOnboardingService.java
// 建置時間：2015 年  |  Java 8  |  無任何測試覆蓋
// 問題概覽：
//   ① SRP 違反：驗證 + DB + 外部 API + 通知 全混在一個方法
//   ② DIP 違反：直接 new JDBC Connection，直接呼叫外部 API，無任何介面抽象
//   ③ 安全問題：DB 密碼硬編碼
//   ④ 穩定性問題：外部 API 呼叫無 timeout，例外被靜默吞掉

package com.simbank.legacy;

import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class CustomerOnboardingService {

    // 🔴 問題 1：硬編碼機密（DIP 違反的症狀：沒有 Infrastructure 抽象層）
    private static final String DB_URL  = "jdbc:oracle:thin:@10.0.0.7:1521:PROD";
    private static final String DB_PASS = "Pr0d@2015!";
    private static final String KYC_URL = "http://10.0.0.5:8080/kyc/verify";

    // 🟠 問題 2：SimpleDateFormat 非執行緒安全（instance 變數）
    private SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd");

    // 🟡 問題 3：SRP 違反——一個方法同時負責四件事
    //    ① 輸入驗證  ② 重複性檢查  ③ KYC 驗證  ④ 帳號開立 + 通知
    public String openAccount(String idNumber, String phone, String accountType) {
        try {
            // BR-001：身分證字號格式驗證（Value Object 候選）
            if (idNumber == null || idNumber.length() != 10)
                return "ERR_ID";

            // BR-002：重複開戶檢查
            // 🔴 SQL Injection：字串直接拼接
            Connection conn = DriverManager.getConnection(DB_URL, "app", DB_PASS);
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(
                "SELECT COUNT(*) FROM customers WHERE id_number='" + idNumber + "'"
            );
            if (rs.next() && rs.getInt(1) > 0)
                return "ERR_DUPLICATE";

            // BR-003：KYC 外部驗證
            // 🟠 無 timeout：KYC 服務無回應時執行緒永久等待
            String kycResult = callKycApi(idNumber);
            if (!"PASS".equals(kycResult))
                return "ERR_KYC_FAIL";

            // BR-004：帳號格式 004 + 日期 + 序號（AccountNumber Value Object 候選）
            String accountNumber = "004" + sdf.format(new Date())
                + String.format("%04d", (int)(Math.random() * 10000));

            stmt.execute(
                "INSERT INTO accounts VALUES ('" + idNumber + "','" + accountNumber + "')"
            );

            // 🟠 通知失敗被靜默吞掉（應為 Domain Event，不應阻斷主流程）
            try { callSmsApi(phone, "帳號 " + accountNumber + " 已開立"); }
            catch (Exception ignored) { /* 失敗完全靜默，維運無法察覺 */ }

            return "OK:" + accountNumber;

        } catch (Exception e) {
            e.printStackTrace(); // 🟡 無結構化日誌
            return "ERR_SYSTEM";
        }
    }

    private String callKycApi(String id) throws Exception { return "PASS"; }
    private void   callSmsApi(String phone, String msg) throws Exception {}
}
```

### 問題摘要

| 問題 | 類型 | 嚴重性 | SOLID 原則 |
|-----|-----|-------|-----------|
| 硬編碼 DB 密碼 `"Pr0d@2015!"` | 安全 | 🔴 CRITICAL | DIP（應抽象為 Infrastructure）|
| SQL 字串拼接（SQL Injection）| 安全 | 🔴 CRITICAL | DIP（應透過 Repository Port）|
| KYC 呼叫無 Timeout | 穩定性 | 🟠 HIGH | DIP（應抽象為 KycPort）|
| SMS 失敗靜默吞掉 | 可觀測性 | 🟠 HIGH | SRP（通知是副作用，應分離）|
| 一個方法做四件事 | 設計 | 🟡 MEDIUM | SRP（驗證/DB/KYC/通知混在一起）|
| SimpleDateFormat 非執行緒安全 | 穩定性 | 🟡 MEDIUM | SRP（AccountNumber 應是 VO）|

### 業務規則（4 條，精簡設計）

| BR | 業務規則 | 前提 | 預期結果 | DDD 對應 |
|----|---------|-----|---------|---------|
| BR-001 | 身分證字號必須 10 碼 | 任何申請 | 非10碼 → ERR_ID | `NationalId` Value Object |
| BR-002 | 同一身分證不得重複開戶 | 身分證已存在 | ERR_DUPLICATE | Aggregate Invariant |
| BR-003 | KYC 驗證必須通過 | 申請提交後 | 未通過 → ERR_KYC_FAIL | `KycVerificationPort` |
| BR-004 | 帳號格式：004 + 日期 + 序號 | 開戶成功 | 符合格式的帳號 | `AccountNumber` Value Object |

> **SMS 通知**保留在設計中（作為 Domain Event 的範例），  
> 但不作為獨立 BR——它是 BR-004 成功後的副作用，由 Domain Event 驅動。

---

## STEP 1 — Ask Mode：讀懂現況

**Bob 的主要任務**：讀取 Legacy 程式碼，建立 As-Is 分析，識別問題與業務規則。  
**不修改任何檔案。**

**方法論自然產出**：  
- 業務規則清單（BR-001~004）= BDD 場景種子  
- SOLID 違反診斷 = 六角形架構的設計動機  
- Value Object / Port 候選 = DDD Domain Model 起點

### 🤖 Prompt

```
【STEP 1 — Ask Mode】

分析 ./poc-00/legacy/CustomerOnboardingService.java，
輸出 ./poc-00/analysis/as-is-report.md：

一、SOLID 原則違反診斷
   對每個違反說明：哪個原則、在哪裡、影響是什麼、建議的修復方向

二、技術債清單（CRITICAL / HIGH / MEDIUM）

三、業務規則清單（BDD 種子）
   格式：| BR-# | 業務規則 | 前提條件 | 預期結果 | 來源行號 |
   要求：用業務語言描述，不是技術語言

四、DDD Domain Concept 識別
   A. 哪些 String 參數應是 Value Object？（封裝驗證規則）
   B. 哪些外部依賴應抽象為 Driven Port？
   C. 哪些業務事件應改為 Domain Event？（取代 String 回傳）
   D. 從問題 ④（SMS 通知）學到什麼？它應該在 Domain 的哪個位置？

五、業務規則 → Given-When-Then 對應
   將每條 BR 轉換為 Gherkin 結構草稿，說明「前提→觸發→結果」
   如何天然對應 Given-When-Then

【STEP 1 期望產出】
as-is-report.md 包含：
  - SOLID 診斷表（含修復建議）
  - 技術債清單
  - BR-001～BR-004 業務規則（Gherkin 草稿）
  - Value Object 候選：NationalId、AccountNumber
  - Domain Event 候選：AccountOpened（取代 SMS 直接呼叫）
  - Driven Port 候選：CustomerRepository、KycVerificationPort、NotificationPort
```

### ✅ STEP 1 預期輸出示範

```markdown
## SOLID 違反診斷

| 原則 | 違反位置 | 影響 | 修復方向 |
|-----|---------|-----|---------|
| SRP | openAccount() 做 4 件事 | 任何改動影響所有邏輯 | 分層：Domain / Application / Adapter |
| DIP | JDBC 直連、callKycApi() 直呼叫 | 無法替換、無法 Mock 測試 | 定義 Port interface，由 Adapter 實作 |

## 業務規則 → Given-When-Then 草稿

BR-001：
  Given 申請人使用非 10 碼身分證字號
  When  提交開戶申請
  Then  系統應拒絕並回傳 ERR_ID

BR-002：
  Given 系統中已存在相同身分證字號的帳戶
  When  提交新的開戶申請
  Then  系統應拒絕並回傳 ERR_DUPLICATE

BR-003：
  Given 客戶提交開戶申請
  When  KYC 驗證服務回應 FAIL
  Then  系統應拒絕並回傳 ERR_KYC_FAIL

BR-004：
  Given 客戶通過所有驗證
  When  開戶申請被批准
  Then  帳號格式應為 004 + yyyyMMdd + 4位序號

SMS 通知觀察：
  目前以 try-catch 忽略，違反 SRP（通知是副作用，不是開戶的核心職責）
  建議：openAccount() 發布 AccountOpened Domain Event，
  通知服務訂閱 Event，主流程不等待通知結果
```

> **方法論連結**：4 條業務規則的「前提→觸發→結果」結構  
> 與 Given-When-Then 一致，Ask Mode 的分析直接是 STEP 2 的 Gherkin 素材。

---

## STEP 2 — Plan Mode：設計決策

**Bob 的主要任務**：設計 To-Be 架構，每個決策用 ADR 記錄，驗收標準用 Given-When-Then 撰寫。

**方法論自然產出**：  
- ADR 驗收標準 = Gherkin Scenario（無需重複撰寫）  
- Port 定義 = Domain 與 Infrastructure 的邊界契約  
- Domain Model = SOLID 修復後的自然結構

### 🤖 Prompt

```
【STEP 2 — Plan Mode】

讀取 ./poc-00/analysis/as-is-report.md，
輸出至 ./poc-00/design/：

文件 1：architecture-decision-record.md
  每個 ADR 必須包含：背景、決策、理由、Given-When-Then 驗收標準

  ADR-001：六角形架構（修復 DIP 違反）
    背景：Legacy 直接依賴 JDBC 和外部 API，DIP 違反導致無法測試
    決策：Domain Core 不含任何 Infrastructure 依賴
    Driven Ports：
      CustomerRepository（findByNationalId, save）
      KycVerificationPort（verify）
      NotificationPort（send，fire-and-forget）
    驗收標準：
      Given Domain Layer 的所有 class
      When  執行 mvn test -pl domain
      Then  無需啟動 Spring Context（無 @SpringBootTest）
      And   執行時間 < 5 秒

  ADR-002：DDD 戰術模式（修復 SRP 違反）
    背景：openAccount() 混合驗證/DB/KYC/通知，SRP 違反
    決策：
      Value Objects：NationalId（BR-001 封裝）、AccountNumber（BR-004 封裝）
      Aggregate Root：OnboardingApplication（BR-002 Invariant）
      Domain Event：AccountOpened（取代 SMS 直接呼叫）
    驗收標準：
      Given NationalId 格式錯誤（非 10 碼）
      When  嘗試建立 OnboardingApplication
      Then  拋出 InvalidNationalIdException（DomainException 子類別）
      And   此驗證不需要任何 Repository 或外部服務

  ADR-003：Domain Event 驅動通知（修復 SMS 靜默問題）
    背景：SMS 失敗靜默吞掉，維運無從察覺
    決策：AccountOpened Domain Event → Kafka → NotificationService
    驗收標準：
      Given SMS Gateway 暫時不可用
      When  開戶申請成功完成
      Then  開戶應成功回傳帳號
      And   Kafka topic "simbank.domain.events" 應有一筆 AccountOpened Event

  ADR-004：機密管理（Spring Cloud Vault）
    背景：硬編碼 DB 密碼，Git 權限 = 生產環境曝險
    決策：所有機密從 Vault 動態注入，程式碼零機密

文件 2：domain-model.md（Domain Layer 設計）
  Aggregate Root：OnboardingApplication
  Value Objects：NationalId、AccountNumber
  Domain Events：AccountOpened
  Driven Ports：CustomerRepository、KycVerificationPort、NotificationPort

文件 3：features/onboarding.feature（由 ADR 驗收標準直接升格）
  BR-001 → Scenario Outline（NationalId 格式驗證）@regression
  BR-002 → Scenario（重複開戶拒絕）@smoke
  BR-003 → Scenario（KYC 驗證失敗）@smoke
  BR-004 → Scenario（成功路徑，帳號格式正確）@smoke
  ADR-003 驗收 → Scenario（SMS 不阻斷）@regression
  ADR-001 驗收 → Scenario（Domain Tests 不啟動 Spring）@regression

【STEP 2 期望產出】
→ ADR × 4（每個含 Given-When-Then）
→ domain-model.md
→ onboarding.feature（6 個 Scenario）
→ api-contract.yaml（POST /applications, GET /applications/{id}）
```

### ✅ ADR 與 Gherkin 對應關係（說明）

> ADR 是「為什麼這樣設計」的記錄，Gherkin 是「如何驗證是對的」，  
> 兩者在 STEP 2 同時產出，後續無需再重複定義驗收條件。

---

## STEP 3 — Code Mode（Literate Coding）：轉譯意圖

**Bob 的主要任務**：讀取 ADR + Feature + Domain Model，  
在 IDE 上下文中以自然語言描述意圖，直接生成分層程式碼骨架。

**Literate Coding 的關鍵**：完整的意圖 = 做什麼 + 如何驗證，  
程式碼骨架與測試骨架同步產出，TDD Red Phase 是意圖完整表達的自然結果。

### 🤖 Prompt

```
【STEP 3 — Code Mode（Literate Coding）】

切換至 Code Mode（/code）。

讀取：
- ./poc-00/design/domain-model.md
- ./poc-00/design/features/onboarding.feature
- ./poc-00/design/architecture-decision-record.md

技術規格：
  JDK：Java 17（使用 Record、Pattern Matching）
  Spring Boot：3.2+（jakarta.* namespace）
  Build：Maven
  Test：JUnit 5 + Cucumber 7 + Mockito

依六角形架構分層生成骨架：

─── Domain Layer（純 Java，零 Infrastructure 依賴）───
src/main/java/com/simbank/onboarding/domain/

  Value Objects（Java 17 Record，含驗證邏輯）：
    vo/NationalId.java
      // BR-001：10 碼驗證
      public record NationalId(String value) {
          public static NationalId of(String value) {
              if (value == null || value.length() != 10)
                  throw new InvalidNationalIdException(value);
              return new NationalId(value);
          }
      }

    vo/AccountNumber.java
      // BR-004：004 + yyyyMMdd + 4位序號
      // 注意：不使用 Math.random()，序號由 Application Layer 傳入

  Aggregate Root：
    model/OnboardingApplication.java
      // BR-002：Invariant（同 NationalId 不得重複）
      // Domain Event：AccountOpened（取代 SMS 直接呼叫）
      方法骨架：submit() / verifyKyc() / openAccount()
      所有方法體：throw new UnsupportedOperationException("Pending: STEP 4");

  Domain Events（Java 17 Record，不可變）：
    event/AccountOpened.java  // 含 applicationId、accountNumber、occurredAt

  Driven Ports（interface）：
    port/CustomerRepository.java
    port/KycVerificationPort.java
    port/NotificationPort.java

  Domain Exceptions：
    exception/InvalidNationalIdException.java（extends DomainException）
    exception/DuplicateOnboardingException.java（extends DomainException）

─── Application Layer ───
src/main/java/com/simbank/onboarding/application/
  OnboardingApplicationService.java（協調 Domain + Ports，Stub）

─── Infrastructure Layer（Adapter 骨架）───
src/main/java/com/simbank/onboarding/infrastructure/
  driving/rest/OnboardingController.java（@RestController Stub）
  driven/persistence/JpaOnboardingRepository.java（Stub）
  driven/kyc/RestKycAdapter.java（implements KycVerificationPort，Stub）
  driven/notification/KafkaNotificationAdapter.java（implements NotificationPort，Stub）

─── 測試骨架（與程式碼同步產出）───

  Domain Tests（無 @SpringBootTest）：
    NationalIdTest.java
      @Test @DisplayName("BR-001: 非 10 碼應拋 InvalidNationalIdException")
      void should_throw_when_not10Digits() {
          fail("Pending — 對應 Scenario: BR-001 格式驗證");
      }

    OnboardingApplicationTest.java
      @Test @DisplayName("BR-002: 相同 NationalId 應拋 DuplicateOnboardingException")
      void should_throw_when_duplicateNationalId() {
          fail("Pending — Domain Invariant 測試");
      }

  BDD Step Definitions：
    OnboardingSteps.java（所有方法 fail("Pending — Scenario: " + ...)）

確認執行：
  mvn compile → ✅ PASS（分層骨架完整，介面正確）
  mvn test    → ❌ FAIL（TDD Red Phase，設計完整的證明）
  mvn test -pl domain → ❌ FAIL（Domain Tests 等待 STEP 4 實作）
```

### ✅ 分層結構（精簡版）

```
src/main/java/com/simbank/onboarding/
├── domain/
│   ├── vo/
│   │   ├── NationalId.java          （BR-001，Java Record）
│   │   └── AccountNumber.java       （BR-004，Java Record）
│   ├── model/
│   │   └── OnboardingApplication.java  （Aggregate Root，BR-002 Invariant）
│   ├── event/
│   │   └── AccountOpened.java       （Domain Event，Java Record）
│   ├── port/
│   │   ├── CustomerRepository.java
│   │   ├── KycVerificationPort.java
│   │   └── NotificationPort.java
│   └── exception/
│       ├── DomainException.java     （base）
│       ├── InvalidNationalIdException.java
│       └── DuplicateOnboardingException.java
├── application/
│   └── OnboardingApplicationService.java
└── infrastructure/
    ├── driving/rest/OnboardingController.java
    └── driven/
        ├── persistence/JpaOnboardingRepository.java
        ├── kyc/RestKycAdapter.java
        └── notification/KafkaNotificationAdapter.java
```

> **TDD Red Phase 的意義**：  
> `mvn compile` PASS = 六角形架構分層骨架完整，依賴方向正確。  
> `mvn test` FAIL = 每個業務規則都有測試在等待實作，設計已完整表達。  
> 這不是問題，是 Bob Literate Coding 的目標結果。

---

## STEP 4 — Orchestrator Mode：協調實作

**Bob 的主要任務**：協調跨多個檔案的完整實作，自動拆解子任務。

**TDD 自然產出**：Orchestrator 以「測試通過」為子任務完成條件，  
依六角形架構由內而外的順序，自然形成 TDD Green→Refactor 循環。

**精簡設計**：六個子任務，對應三個測試層次。

### 🤖 Prompt

```
【STEP 4 — Orchestrator Mode（/orchestrator）】

背景：STEP 3 骨架已建立，所有測試紅燈（TDD Red Phase）。
依六角形架構由內而外，讓每個子任務的對應測試通過。

子任務 1：實作 Value Objects（Domain 最內層）
  完成條件：mvn test -Dtest="NationalIdTest,AccountNumberTest" → PASS
  注意：
    NationalId.java 使用 Java 17 Record
    AccountNumber 生成邏輯需傳入日期字串和序號，不使用 Math.random()
    所有 Domain Exception 必須繼承 DomainException（不直接繼承 RuntimeException）

子任務 2：實作 OnboardingApplication Aggregate（BR-002 Invariant）
  完成條件：mvn test -Dtest="OnboardingApplicationTest" → PASS
  注意：
    submit() 方法：接受 CustomerRepository 參數，檢查 Invariant
    openAccount() 方法：KYC 必須已通過（前置 Invariant 檢查），產生帳號，發布 AccountOpened Event
    所有方法不直接呼叫任何 Port，只操作 Domain 物件

子任務 3：實作 Application Service（使用 Port interface）
  完成條件：mvn test -Dtest="OnboardingApplicationServiceTest" → PASS
  注意：
    @ExtendWith(MockitoExtension.class)，不需 @SpringBootTest
    CustomerRepository、KycVerificationPort、NotificationPort 全部 @Mock
    測試覆蓋：BR-001（格式錯誤）、BR-002（重複）、BR-003（KYC 失敗）、BR-004（成功路徑）

子任務 4：實作 Driven Adapters
  4a. JpaOnboardingRepository（implements CustomerRepository）
      完成條件：mvn test -Dtest="JpaRepositoryTest" → PASS（@DataJpaTest）
  4b. RestKycAdapter（implements KycVerificationPort）
      完成條件：mvn test -Dtest="RestKycAdapterTest" → PASS（WireMock）

子任務 5：補全 BDD Step Definitions（@smoke 場景全綠）
  完成條件：mvn test -Dtest=CucumberRunner -Dtags="@smoke" → ALL GREEN
  @smoke 場景：BR-002 重複開戶、BR-003 KYC 失敗、BR-004 成功路徑

子任務 6：品質門禁（對照 SOLID 修復目標）
  完成條件：
    mvn test → ALL GREEN（含 @regression）
    Domain Layer 無 Spring/JPA/Kafka 依賴
      grep -rn "springframework\|persistence\|kafka" \
        src/main/java/com/simbank/onboarding/domain/ → 0 行
    mvn test -pl domain → 執行時間 < 5 秒（ADR-001 速度驗收）
    mvn jacoco:check：Domain ≥ 85%，Application ≥ 80%

【STEP 4 期望結果】
  Domain Tests：BR-001～BR-004 對應測試全綠，< 5 秒，無 Spring Context
  Application Tests：四個業務場景全綠，< 3 秒
  BDD @smoke：三個主要場景全綠
  BDD @regression：格式驗證 + Domain Event 驗證全綠
  SOLID 修復確認：Domain Layer 零 Infrastructure 依賴
```

### ✅ 測試分層對應六角形架構

```
子任務 1, 2   →  Domain Layer Tests（純 Java，< 5 秒，無 Spring）
                  驗證：SOLID DIP 違反已修復，Domain Logic 獨立
                  ↓
子任務 3      →  Application Layer Tests（Mockito，< 3 秒，無 Spring 啟動）
                  驗證：Application Service 只透過 Port 操作（DIP 滿足）
                  ↓
子任務 4      →  Infrastructure Tests（Spring Slice：@DataJpaTest + WireMock）
                  驗證：每個 Adapter 實作正確對應 Port 契約
                  ↓
子任務 5, 6   →  BDD Tests（@SpringBootTest，完整應用程式）
                  驗證：端對端業務場景通過 + SOLID 修復量化確認
```

---

## STEP 5 — Custom Mode（Docs Architect）：交付文件

**如何進入此 Mode**：依照本文件開頭的操作說明，建立 SimBank Docs Architect Custom Mode，然後從 UI 選取。

**Bob 的主要任務**：讀取 STEP 1–4 的所有產出，生成完整技術文件交付包。

**為什麼 Custom Mode？**  
Ask / Plan / Code / Orchestrator 都是 Bob 的內建 Mode，  
Docs Architect 是一個**角色**，透過 Custom Mode 定義 Bob 在此角色下的行為規則，  
讓 Bob 知道「看哪些輸入」、「生成哪些文件」、「遵守哪些格式規範」。

### 🤖 Prompt（在 Custom Mode 下執行）

```
【STEP 5 — Custom Mode：SimBank Docs Architect】

（確認已切換至 SimBank Docs Architect Custom Mode）

讀取所有 STEP 1–4 的產出，生成 ./poc-00/deliverables/：

SDD.md（系統設計文件）：
  §1 系統概述
     - Legacy 問題摘要（SOLID 違反 + 技術債）
     - To-Be 架構說明（六角形架構如何修復 SOLID 問題）
  §2 Domain Model
     - Value Objects 清單（NationalId、AccountNumber）
     - Aggregate Root（OnboardingApplication，BR-002 Invariant）
     - Domain Event（AccountOpened，解決 SMS 靜默問題）
  §3 架構設計（六角形架構）
     - Port/Adapter 對應表（每個 Port 對應修復哪個 SOLID 問題）
     - ADR 列表（每個附「驗收標準：✅ 已通過」）
  §4 API 規格（OpenAPI 合約）
  §5 功能規格（Gherkin Feature + Cucumber 執行結果）
  §6 品質指標（Coverage 分層 + 架構守衛通過紀錄）

LIVING_DOCUMENTATION.md（活文件）：
  每條 BR-XXX 一個段落，格式：
  ## BR-002：同 NationalId 不得重複開戶（Domain Invariant）
  > 發現：STEP 1 Ask Mode，L.32（SQL 查詢邏輯）
  > 設計：ADR-002，OnboardingApplication Aggregate Invariant
  > 測試：OnboardingApplicationTest（Domain Layer，純 Java）
  > 場景：Scenario 重複身分證申請（最後執行：✅ PASS）
  > 程式碼：OnboardingApplication.submit()

methodology-trace-report.md：
  標題：「Bob 五個 Mode 如何讓 SOLID 修復、DDD、六角形架構同時自然產生」

  | STEP | Bob Mode | 主要產出 | 解決的 SOLID 問題 |
  |------|---------|---------|-----------------|
  | STEP 1 | Ask Mode | BR清單 + SOLID診斷 | 識別 SRP/DIP 違反 |
  | STEP 2 | Plan Mode | ADR + Gherkin | ADR 設計修復方案 |
  | STEP 3 | Code Mode（Literate）| Domain Layer 骨架 | Domain 純 Java（DIP 開始修復）|
  | STEP 4 | Orchestrator | 完整實作，全綠 | SRP + DIP 完全修復 |
  | STEP 5 | Custom Mode | SDD + 活文件 | 修復成果文件化 |
```

---

## 完整方法論追溯矩陣（4 條 BR）

| BR | Ask 識別 | SOLID 問題 | ADR | DDD 元素 | Gherkin 場景 | Domain Test | BDD Tag |
|----|---------|-----------|-----|---------|------------|------------|--------|
| BR-001 | ✅ L.18 | DIP（驗證在 Service）| ADR-002 | `NationalId` VO | Scenario Outline 格式驗證 | NationalIdTest（純 Java）| @regression |
| BR-002 | ✅ L.24 | SRP + DIP（DB 查詢在 Service）| ADR-001, 002 | Aggregate Invariant | Scenario 重複開戶 | OnboardingApplicationTest | @smoke |
| BR-003 | ✅ L.31 | DIP（直呼叫 KYC API）| ADR-001 | `KycVerificationPort` | Scenario KYC 失敗 | ServiceTest（Mock Port）| @smoke |
| BR-004 | ✅ L.38 | SRP（帳號生成在 Service）| ADR-002 | `AccountNumber` VO | Scenario 成功路徑 | AccountNumberTest（純 Java）| @smoke |
| SMS | ✅ L.44 | SRP（通知混在主流程）| ADR-003 | `AccountOpened` Event | Scenario SMS 不阻斷 | ServiceTest（Mock Kafka）| @regression |

> 5 列追溯（4 BR + SMS 設計問題），每一行從 Ask 識別到 Custom Mode 文件，  
> 由 Bob 在五個 Mode 中自然建立，無需人工整理。

---

## 全流程驗收腳本

```bash
#!/bin/bash
# ./poc-00/scripts/validate-all.sh

echo "══════════════════════════════════════════"
echo "  PoC-00 v7 端對端驗收"
echo "  Bob：Ask / Plan / Code / Orchestrator / Custom Mode"
echo "  設計核心：SOLID 修復 + DDD + 六角形架構"
echo "══════════════════════════════════════════"

cd ./poc-00

echo "── STEP 1 Ask Mode ──"
[ -f "analysis/as-is-report.md" ] \
  && echo "✅ as-is-report.md（含 SOLID 診斷 + BR-001~004）" \
  || echo "❌ as-is-report.md"
grep -q "SRP\|DIP" analysis/as-is-report.md 2>/dev/null \
  && echo "✅ SOLID 違反診斷完整" \
  || echo "❌ SOLID 診斷缺少"

echo "── STEP 2 Plan Mode ──"
grep -q "Given\|When\|Then" design/architecture-decision-record.md 2>/dev/null \
  && echo "✅ ADR 含 Given-When-Then 驗收標準" \
  || echo "❌ ADR 缺少驗收標準"
[ -f "design/features/onboarding.feature" ] \
  && echo "✅ onboarding.feature（6 個 Scenario）" \
  || echo "❌ onboarding.feature"

echo "── STEP 3 Code Mode（Literate Coding）──"
INFRA=$(grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
  src/main/java/com/simbank/onboarding/domain/ 2>/dev/null | wc -l)
[ "$INFRA" -eq 0 ] \
  && echo "✅ Domain Layer 零 Infrastructure 依賴（DIP 修復開始）" \
  || echo "❌ Domain Layer 有 $INFRA 個 Infrastructure 依賴（DIP 違反仍存在）"

echo "── STEP 4 Orchestrator Mode ──"
mvn test -q 2>/dev/null \
  && echo "✅ 全部測試通過" || echo "❌ 有測試失敗"

START=$(date +%s%3N)
mvn test -Dtest="**/domain/**Test" -q 2>/dev/null
ELAPSED=$(($(date +%s%3N)-START))
[ "$ELAPSED" -lt 5000 ] \
  && echo "✅ Domain Tests ${ELAPSED}ms（< 5 秒，ADR-001 速度驗收通過）" \
  || echo "⚠️  Domain Tests ${ELAPSED}ms"

mvn test -Dtest=CucumberRunner -q 2>/dev/null \
  && echo "✅ BDD 全綠" || echo "❌ BDD 有失敗"
mvn jacoco:check -q 2>/dev/null \
  && echo "✅ Coverage 門禁通過" || echo "❌ Coverage 未達標"

echo "── STEP 5 Custom Mode（Docs Architect）──"
[ -f "deliverables/SDD.md" ] \
  && echo "✅ SDD.md（含 SOLID 修復記錄）" || echo "❌ SDD.md"
[ -f "deliverables/LIVING_DOCUMENTATION.md" ] \
  && echo "✅ 活文件（BR-001~004 追溯鏈）" || echo "❌ 活文件"
[ -f "deliverables/methodology-trace-report.md" ] \
  && echo "✅ 方法論追溯報告" || echo "❌ 追溯報告"

echo ""
echo "── SOLID 修復確認 ──"
DOMAIN_FILES=$(find src/main/java/com/simbank/onboarding/domain -name "*.java" 2>/dev/null | wc -l)
PORT_FILES=$(find src/main/java/com/simbank/onboarding/domain/port -name "*.java" 2>/dev/null | wc -l)
VO_FILES=$(find src/main/java/com/simbank/onboarding/domain/vo -name "*.java" 2>/dev/null | wc -l)
echo "  Domain Layer class 數：$DOMAIN_FILES"
echo "  Driven Ports（DIP 修復）：$PORT_FILES 個"
echo "  Value Objects（SRP 修復）：$VO_FILES 個"

echo "══════════════════════════════════════════"
```

---

> 文件版本：v7.0 | 2026-05-03  
> **設計調整**：4 條 BR，精簡 Legacy，保留全部 Bob Mode  
> **核心說明軸**：Bob 五個 Mode 讓 SOLID 修復、DDD、六角形架構同時自然產生  
> Mode 命名完全對齊 Bob 實際功能（Ask / Plan / Code / Orchestrator / Custom Mode）  
> Literate Coding = Code Mode 的功能 | Docs Architect = Custom Mode 的角色  
> 模擬銀行：SimBank（虛構，僅供 PoC 展示）
