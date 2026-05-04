Feature: 客戶開戶申請
  作為 SimBank 客戶
  我想要申請開立新帳戶
  以便我可以使用銀行服務

  Background:
    Given 系統已啟動
    And 資料庫已清空

  @regression @br-001
  Scenario Outline: 身分證字號格式驗證
    Given 客戶提供身分證字號 "<nationalId>"
    When 客戶提交開戶申請
    Then 系統應回應 HTTP <statusCode>
    And 錯誤訊息應為 "<errorMessage>"

    Examples:
      | nationalId | statusCode | errorMessage                          |
      | 12345      | 400        | 身分證字號必須為 10 碼，實際長度: 5    |
      | A12345678  | 400        | 身分證字號必須為 10 碼，實際長度: 9    |
      | ABCDEFGHIJ | 400        | 身分證字號必須為 10 碼，實際長度: 10   |

  @smoke @br-002
  Scenario: 重複開戶應被拒絕
    Given 客戶 "A123456789" 已經開立帳戶 "004202605040001"
    When 相同客戶再次提交開戶申請
    Then 系統應回應 HTTP 409 Conflict
    And 錯誤訊息應為 "身分證字號 A123456789 已存在"
    And 錯誤代碼應為 "ERR_DUPLICATE"

  @smoke @br-003
  Scenario: KYC 驗證失敗應拒絕開戶
    Given KYC 系統已啟動
    And 身分證字號 "B987654321" 的 KYC 驗證結果為 "FAIL"
    And 失敗原因為 "信用評分不足"
    When 客戶提交開戶申請
    Then 系統應回應 HTTP 422 Unprocessable Entity
    And 錯誤訊息應為 "KYC 驗證失敗: 信用評分不足"
    And 錯誤代碼應為 "ERR_KYC_FAIL"
    And 申請狀態應為 "REJECTED"

  @smoke @br-001 @br-002 @br-003 @br-004
  Scenario: 成功開戶並產生正確格式的帳號
    Given 客戶 "A123456789" 尚未開立帳戶
    And KYC 驗證結果為 "PASS"
    And 當前日期為 "2026-05-04"
    And 當日序號為 1
    When 客戶提交開戶申請
    Then 系統應回應 HTTP 201 Created
    And 回應應包含帳號 "004202605040001"
    And 帳號格式應符合 "004 + yyyyMMdd + 4位序號"
    And 申請狀態應為 "APPROVED"

  @regression @adr-003
  Scenario: SMS Gateway 不可用時開戶仍應成功
    Given 客戶 "C111222333" 尚未開立帳戶
    And KYC 驗證結果為 "PASS"
    And SMS Gateway 暫時不可用（HTTP 503）
    When 客戶提交開戶申請
    Then 系統應回應 HTTP 201 Created
    And 回應應包含帳號
    And 申請狀態應為 "APPROVED"
    And Kafka topic "simbank.domain.events" 應有一筆 AccountOpened Event
    And 系統日誌應記錄 "SMS notification will be sent asynchronously"

  @regression @adr-001
  Scenario: Domain Layer 測試應快速執行且無 Infrastructure 依賴
    Given Domain Layer 的所有測試類別
    And 測試路徑為 "src/test/java/com/simbank/onboarding/domain/"
    When 執行 Maven 測試指令
    Then 所有測試應通過
    And 執行時間應小於 5 秒
    And 測試類別不應包含 @SpringBootTest 註解
    And 測試應使用 Mockito 或 Test Doubles
    And 不應啟動任何外部服務（資料庫、Kafka、HTTP Server）