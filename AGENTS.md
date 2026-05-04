# AGENTS.md

This file provides guidance to agents when working with code in this repository.

- 可發現的程式碼僅是位於 `poc-00/` 下的 PoC；目前唯一的原始碼檔案是 `poc-00/legacy/CustomerOnboardingService.java`，因此即使驗證腳本引用了 Maven 版型，也不要假設完整的 Maven 專案樹已存在。
- `poc-00/scripts/validate-all.sh` 必須從儲存庫根目錄以 `./poc-00/scripts/validate-all.sh` 執行；它一開始就會 `cd ./poc-00`，若在 `poc-00/` 內部啟動會讓相對路徑失效。
- 目前能證實的驗證指令只有腳本中的這些：`mvn test -q`、`mvn test -Dtest="**/domain/**Test" -q`、`mvn test -Dtest=CucumberRunner -q`、`mvn jacoco:check -q`。請將它們視為目標專案的預期指令，但在依賴前先確認 Maven 目錄結構是否真的存在。
- 預期架構是寫在驗證器裡，而不是已簽入的程式碼裡：domain 類別預期放在 `src/main/java/com/simbank/onboarding/domain/`，ports 在 `domain/port/`，value objects 在 `domain/vo/`。
- 專案有一個特別的門檻：domain layer 不可出現 `org.springframework`、`jakarta.persistence`、`org.apache.kafka` 這些 import；請保持 domain 程式碼不依賴這些基礎設施套件。
- 另一個專案特定驗收門檻要求純 domain 測試必須在 5 秒內完成；避免讓設計把外部系統或厚重組態拉進 domain 測試。
- 傳統服務中的商業規則以 `BR-001` 到 `BR-004` 直接標記；若你把行為抽出到新程式碼或文件，請保留這些識別碼，因為後續交付物名稱是靠這組標記做追溯。
- 傳統檔案展示的是這個 PoC 想修復的反模式，而不是應該延續的寫法：硬編碼機密、SQL 字串拼接、直接使用 `DriverManager`、吞掉通知失敗，以及用過寬的 `catch (Exception)` 回傳狀態字串。
- 傳統程式的錯誤訊號是字串合約：`ERR_ID`、`ERR_DUPLICATE`、`ERR_KYC_FAIL`、`ERR_SYSTEM`、`OK:<account>`；若新增相容層或特性測試，必須精確比對這些回傳值。
- 傳統服務以共享的 `SimpleDateFormat("yyyyMMdd")` 實例處理日期，這是刻意保留的不安全實作；若進行現代化改寫，應把它當成要修掉的缺陷，而不是慣例。