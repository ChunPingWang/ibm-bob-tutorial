# Domain Model Design

**專案**: SimBank Customer Onboarding  
**日期**: 2026-05-04  
**相關文件**: [`architecture-decision-record.md`](architecture-decision-record.md), [`as-is-report.md`](../analysis/as-is-report.md)

---

## 概述 (Overview)

本文件定義 Customer Onboarding 的 Domain Layer 設計，遵循 DDD 戰術模式與六角形架構原則。Domain Layer 完全獨立於基礎設施，不依賴任何 Framework 或外部系統。

### 設計原則

1. **零 Infrastructure 依賴**: 不使用 `org.springframework`, `jakarta.persistence`, `org.apache.kafka`
2. **純 Java 實作**: 使用標準 Java API（`java.time`, `java.util` 等）
3. **不變性優先**: Value Objects 為 immutable
4. **明確的商業規則**: BR-001~BR-004 明確對應到程式碼結構
5. **可測試性**: 所有 Domain Logic 可在 < 5 秒內測試完成

---

## 架構概覽

```
src/main/java/com/simbank/onboarding/domain/
├── model/
│   ├── OnboardingApplication.java        # Aggregate Root
│   ├── Customer.java                     # Entity
│   ├── ApplicationStatus.java            # Enum
│   └── AccountType.java                  # Enum
├── vo/                                   # Value Objects
│   ├── NationalId.java                   # BR-001
│   ├── AccountNumber.java                # BR-004
│   ├── PhoneNumber.java
│   └── KycVerificationResult.java
├── event/                                # Domain Events
│   ├── DomainEvent.java                  # Interface
│   └── AccountOpened.java
├── port/                                 # Driven Ports
│   ├── CustomerRepository.java
│   ├── KycVerificationPort.java
│   └── NotificationPort.java
├── service/                              # Domain Services
│   ├── AccountNumberGenerator.java
│   └── DuplicateCheckService.java
└── exception/                            # Domain Exceptions
    ├── DomainException.java              # Base
    ├── InvalidNationalIdException.java
    ├── DuplicateCustomerException.java
    ├── KycVerificationFailedException.java
    └── InvalidStateException.java
```

---

## 1. Aggregate Root

### OnboardingApplication

**職責**: 管理開戶申請的生命週期與不變性（Invariants）

**屬性**:
```java
public class OnboardingApplication {
    private final UUID id;
    private final NationalId nationalId;
    private final PhoneNumber phoneNumber;
    private final AccountType accountType;
    private ApplicationStatus status;
    private AccountNumber accountNumber;
    private final Instant createdAt;
    private Instant approvedAt;
    private final List<DomainEvent> domainEvents;
}
```

**核心方法**:

#### `create()` - 建立申請
```java
public static OnboardingApplication create(
    NationalId nationalId,
    PhoneNumber phoneNumber,
    AccountType accountType
) {
    // BR-001: NationalId 已在 Value Object 建構時驗證
    // BR-002: 重複性檢查由 Application Service 透過 Repository 執行
    
    OnboardingApplication application = new OnboardingApplication(
        UUID.randomUUID(),
        nationalId,
        phoneNumber,
        accountType,
        ApplicationStatus.PENDING,
        Instant.now()
    );
    
    return application;
}
```

#### `approve()` - 核准申請（BR-004）
```java
public void approve(AccountNumber accountNumber) {
    if (this.status != ApplicationStatus.PENDING) {
        throw new InvalidStateException(
            "只有待審核申請可被核准，目前狀態: " + this.status
        );
    }
    
    this.status = ApplicationStatus.APPROVED;
    this.accountNumber = accountNumber;
    this.approvedAt = Instant.now();
    
    // 產生 Domain Event（取代直接呼叫 SMS）
    this.domainEvents.add(new AccountOpened(
        this.id,
        this.nationalId,
        this.accountNumber,
        this.phoneNumber,
        this.approvedAt
    ));
}
```

#### `reject()` - 拒絕申請（BR-003）
```java
public void reject(String reason) {
    if (this.status != ApplicationStatus.PENDING) {
        throw new InvalidStateException(
            "只有待審核申請可被拒絕，目前狀態: " + this.status
        );
    }
    
    this.status = ApplicationStatus.REJECTED;
    // 不產生 AccountOpened Event
}
```

**Invariants（不變性）**:
- 申請一旦核准，不可再次核准或拒絕
- 申請一旦拒絕，不可再次核准
- 只有 APPROVED 狀態的申請才有 `accountNumber`

---

## 2. Value Objects

### NationalId（BR-001）

**職責**: 封裝台灣身分證字號驗證邏輯

```java
public final class NationalId {
    private final String value;
    
    public NationalId(String value) {
        if (value == null) {
            throw new InvalidNationalIdException("身分證字號不可為 null");
        }
        
        if (value.length() != 10) {
            throw new InvalidNationalIdException(
                "身分證字號必須為 10 碼，實際長度: " + value.length()
            );
        }
        
        // TODO: 實作台灣身分證檢查碼驗證
        // 第一碼: A-Z (對應數字 10-35)
        // 第二碼: 1=男性, 2=女性
        // 第 3-9 碼: 流水號
        // 第 10 碼: 檢查碼
        
        this.value = value.toUpperCase();
    }
    
    public String getValue() {
        return value;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NationalId)) return false;
        NationalId that = (NationalId) o;
        return value.equals(that.value);
    }
    
    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
```

**驗證規則**:
- 長度必須為 10 碼
- 不可為 null
- 未來可擴展: 檢查碼驗證、外籍人士統一證號

---

### AccountNumber（BR-004）

**職責**: 封裝帳號格式生成邏輯

```java
public final class AccountNumber {
    private static final String BANK_CODE = "004";
    private static final DateTimeFormatter DATE_FORMATTER = 
        DateTimeFormatter.ofPattern("yyyyMMdd");
    
    private final String value;
    
    private AccountNumber(String value) {
        this.value = value;
    }
    
    /**
     * 生成帳號: 004 + yyyyMMdd + 4位序號
     * 範例: 004202605040001
     */
    public static AccountNumber generate(LocalDate date, int sequence) {
        if (sequence < 0 || sequence > 9999) {
            throw new IllegalArgumentException(
                "序號必須在 0-9999 之間，實際值: " + sequence
            );
        }
        
        String formatted = String.format("%s%s%04d",
            BANK_CODE,
            date.format(DATE_FORMATTER),
            sequence
        );
        
        return new AccountNumber(formatted);
    }
    
    /**
     * 從既有字串建立（用於從資料庫載入）
     */
    public static AccountNumber of(String value) {
        if (value == null || value.length() != 15) {
            throw new IllegalArgumentException(
                "帳號格式錯誤，必須為 15 碼"
            );
        }
        
        if (!value.startsWith(BANK_CODE)) {
            throw new IllegalArgumentException(
                "帳號必須以 " + BANK_CODE + " 開頭"
            );
        }
        
        return new AccountNumber(value);
    }
    
    public String getValue() {
        return value;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AccountNumber)) return false;
        AccountNumber that = (AccountNumber) o;
        return value.equals(that.value);
    }
    
    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
```

**格式規則**:
- 固定 15 碼
- 前 3 碼: 銀行代碼 "004"
- 中間 8 碼: 日期 yyyyMMdd
- 後 4 碼: 序號 0000-9999

---

### PhoneNumber

**職責**: 封裝台灣手機號碼驗證

```java
public final class PhoneNumber {
    private final String value;
    
    public PhoneNumber(String value) {
        if (value == null) {
            throw new IllegalArgumentException("手機號碼不可為 null");
        }
        
        // 移除空白與連字號
        String cleaned = value.replaceAll("[\\s-]", "");
        
        // 台灣手機號碼: 09 開頭，共 10 碼
        if (!cleaned.matches("^09\\d{8}$")) {
            throw new IllegalArgumentException(
                "手機號碼格式錯誤，必須為 09 開頭的 10 碼數字"
            );
        }
        
        this.value = cleaned;
    }
    
    public String getValue() {
        return value;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PhoneNumber)) return false;
        PhoneNumber that = (PhoneNumber) o;
        return value.equals(that.value);
    }
    
    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
```

---

### KycVerificationResult

**職責**: 封裝 KYC 驗證結果（BR-003）

```java
public final class KycVerificationResult {
    private final KycStatus status;
    private final String reason;
    private final Instant verifiedAt;
    
    public enum KycStatus {
        PASS,
        FAIL,
        PENDING
    }
    
    private KycVerificationResult(KycStatus status, String reason, Instant verifiedAt) {
        this.status = status;
        this.reason = reason;
        this.verifiedAt = verifiedAt;
    }
    
    public static KycVerificationResult pass() {
        return new KycVerificationResult(KycStatus.PASS, null, Instant.now());
    }
    
    public static KycVerificationResult fail(String reason) {
        return new KycVerificationResult(KycStatus.FAIL, reason, Instant.now());
    }
    
    public boolean isPassed() {
        return status == KycStatus.PASS;
    }
    
    public KycStatus getStatus() {
        return status;
    }
    
    public String getReason() {
        return reason;
    }
}
```

---

## 3. Domain Events

### DomainEvent（介面）

```java
public interface DomainEvent {
    UUID getEventId();
    Instant getOccurredAt();
    String getEventType();
}
```

### AccountOpened

**職責**: 表示帳號已成功開立的事實

```java
public final class AccountOpened implements DomainEvent {
    private final UUID eventId;
    private final UUID applicationId;
    private final NationalId nationalId;
    private final AccountNumber accountNumber;
    private final PhoneNumber phoneNumber;
    private final Instant occurredAt;
    
    public AccountOpened(
        UUID applicationId,
        NationalId nationalId,
        AccountNumber accountNumber,
        PhoneNumber phoneNumber,
        Instant occurredAt
    ) {
        this.eventId = UUID.randomUUID();
        this.applicationId = applicationId;
        this.nationalId = nationalId;
        this.accountNumber = accountNumber;
        this.phoneNumber = phoneNumber;
        this.occurredAt = occurredAt;
    }
    
    @Override
    public UUID getEventId() {
        return eventId;
    }
    
    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }
    
    @Override
    public String getEventType() {
        return "AccountOpened";
    }
    
    // Getters...
}
```

**用途**:
- 觸發 SMS 通知（非同步）
- 觸發其他下游系統（如 CRM、Data Warehouse）
- 稽核日誌

---

## 4. Driven Ports（介面）

### CustomerRepository

**職責**: 客戶資料持久化

```java
public interface CustomerRepository {
    /**
     * 根據身分證字號查詢客戶
     * @return Optional.empty() 如果客戶不存在
     */
    Optional<Customer> findByNationalId(NationalId nationalId);
    
    /**
     * 儲存客戶
     * @return 儲存後的客戶（含 ID）
     */
    Customer save(Customer customer);
    
    /**
     * 檢查身分證字號是否已存在（BR-002）
     */
    boolean existsByNationalId(NationalId nationalId);
}
```

---

### KycVerificationPort

**職責**: KYC 外部驗證（BR-003）

```java
public interface KycVerificationPort {
    /**
     * 驗證身分證字號
     * @throws KycVerificationException 當外部系統不可用時
     */
    KycVerificationResult verify(NationalId nationalId);
}
```

---

### NotificationPort

**職責**: 通知發送（非同步）

```java
public interface NotificationPort {
    /**
     * 發送 Domain Event（Fire-and-forget）
     * 實作應將 Event 發布到訊息佇列（如 Kafka）
     */
    void publish(DomainEvent event);
}
```

---

## 5. Domain Services

### AccountNumberGenerator

**職責**: 生成唯一帳號（BR-004）

```java
public class AccountNumberGenerator {
    private final CustomerRepository customerRepository;
    
    public AccountNumberGenerator(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }
    
    /**
     * 生成唯一帳號
     * 策略: 使用當日日期 + 遞增序號
     */
    public AccountNumber generate() {
        LocalDate today = LocalDate.now();
        int sequence = 1;
        
        // 查詢當日最大序號（由 Repository 實作）
        // 這裡簡化為從 1 開始
        
        AccountNumber accountNumber;
        do {
            accountNumber = AccountNumber.generate(today, sequence);
            sequence++;
        } while (accountNumberExists(accountNumber));
        
        return accountNumber;
    }
    
    private boolean accountNumberExists(AccountNumber accountNumber) {
        // 由 Repository 實作檢查
        return false; // 簡化實作
    }
}
```

---

### DuplicateCheckService

**職責**: 檢查重複開戶（BR-002）

```java
public class DuplicateCheckService {
    private final CustomerRepository customerRepository;
    
    public DuplicateCheckService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }
    
    /**
     * 檢查是否為重複開戶
     * @throws DuplicateCustomerException 如果客戶已存在
     */
    public void checkDuplicate(NationalId nationalId) {
        if (customerRepository.existsByNationalId(nationalId)) {
            throw new DuplicateCustomerException(
                "身分證字號 " + nationalId.getValue() + " 已存在"
            );
        }
    }
}
```

---

## 6. Domain Exceptions

### DomainException（基礎類別）

```java
public abstract class DomainException extends RuntimeException {
    protected DomainException(String message) {
        super(message);
    }
    
    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

### 具體例外

```java
public class InvalidNationalIdException extends DomainException {
    public InvalidNationalIdException(String message) {
        super(message);
    }
}

public class DuplicateCustomerException extends DomainException {
    public DuplicateCustomerException(String message) {
        super(message);
    }
}

public class KycVerificationFailedException extends DomainException {
    public KycVerificationFailedException(String message) {
        super(message);
    }
}

public class InvalidStateException extends DomainException {
    public InvalidStateException(String message) {
        super(message);
    }
}
```

---

## 7. 商業規則對應表

| 規則 ID | 規則描述 | Domain 元件 | 驗證時機 |
|---------|----------|-------------|----------|
| BR-001 | 身分證字號格式驗證 | [`NationalId`](#nationalid-br-001) | Value Object 建構時 |
| BR-002 | 重複開戶檢查 | [`DuplicateCheckService`](#duplicatecheckservice) | Application Service 層 |
| BR-003 | KYC 外部驗證 | [`KycVerificationPort`](#kycverificationport) | Application Service 層 |
| BR-004 | 帳號格式生成規則 | [`AccountNumber`](#accountnumber-br-004) | Domain Service 層 |

---

## 8. 測試策略

### Unit Tests（Domain Layer）

**目標**: < 5 秒執行完成，無外部依賴

```
src/test/java/com/simbank/onboarding/domain/
├── vo/
│   ├── NationalIdTest.java
│   │   ├── testValidNationalId()
│   │   ├── testInvalidLength()
│   │   └── testNullValue()
│   ├── AccountNumberTest.java
│   │   ├── testGenerate()
│   │   ├── testInvalidSequence()
│   │   └── testOf()
│   └── PhoneNumberTest.java
├── model/
│   └── OnboardingApplicationTest.java
│       ├── testCreate()
│       ├── testApprove()
│       ├── testReject()
│       └── testInvalidStateTransition()
└── service/
    └── DuplicateCheckServiceTest.java
        └── testCheckDuplicate_withMockRepository()
```

**範例測試**:
```java
@Test
void testNationalId_invalidLength_shouldThrowException() {
    // Given
    String invalidId = "12345";
    
    // When & Then
    assertThrows(InvalidNationalIdException.class, () -> {
        new NationalId(invalidId);
    });
}

@Test
void testOnboardingApplication_approve_shouldGenerateEvent() {
    // Given
    OnboardingApplication app = OnboardingApplication.create(
        new NationalId("A123456789"),
        new PhoneNumber("0912345678"),
        AccountType.SAVINGS
    );
    AccountNumber accountNumber = AccountNumber.generate(LocalDate.now(), 1);
    
    // When
    app.approve(accountNumber);
    
    // Then
    assertEquals(ApplicationStatus.APPROVED, app.getStatus());
    assertEquals(1, app.getDomainEvents().size());
    assertTrue(app.getDomainEvents().get(0) instanceof AccountOpened);
}
```

---

## 9. 依賴規則驗證

### 零 Infrastructure 依賴

**驗證指令**（來自 [`validate-all.sh`](../scripts/validate-all.sh)）:
```bash
grep -rn "org.springframework\|jakarta.persistence\|org.apache.kafka" \
  src/main/java/com/simbank/onboarding/domain/ | wc -l
```

**預期結果**: `0`

### 允許的依賴

✅ **允許**:
- `java.util.*`
- `java.time.*`
- `java.util.function.*`
- `java.util.stream.*`

❌ **禁止**:
- `org.springframework.*`
- `jakarta.persistence.*`
- `org.apache.kafka.*`
- `javax.servlet.*`
- 任何 Infrastructure 相關套件

---

## 10. 未來擴展

### 可能的新需求

1. **未成年人開戶**: 需監護人同意
   - 新增 `GuardianConsent` Value Object
   - 修改 `OnboardingApplication` 加入監護人資訊

2. **VIP 客戶快速通道**: 跳過部分驗證
   - 新增 `CustomerTier` Enum
   - 使用 Strategy Pattern 處理不同驗證流程

3. **外籍人士統一證號**: 不同格式
   - 擴展 `NationalId` 支援多種格式
   - 或建立 `ForeignerIdNumber` 子類別

4. **多幣別帳戶**: 支援外幣帳戶
   - 新增 `Currency` Value Object
   - 修改 `AccountType` 加入幣別資訊

---

## 總結

此 Domain Model 設計達成以下目標：

1. ✅ **零 Infrastructure 依賴**: 完全符合 ADR-001
2. ✅ **商業規則明確**: BR-001~BR-004 清楚對應
3. ✅ **高可測試性**: 所有邏輯可快速測試（< 5 秒）
4. ✅ **符合 DDD**: 使用 Aggregate、Value Object、Domain Event
5. ✅ **易於擴展**: 遵循 Open-Closed Principle

**下一步**: 參考 [`onboarding.feature`](features/onboarding.feature) 了解 BDD 驗收測試