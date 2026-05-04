# 專案程式撰寫規則（僅限非顯而易見資訊）

- 目前唯一已簽入的實作是 `poc-00/legacy/CustomerOnboardingService.java`；任何新的 `src/main/java/...` 結構都是從 `poc-00/scripts/validate-all.sh` 推知，而不是來自現有程式碼。
- 若你為這個 PoC 新增 domain 程式碼，請讓 `src/main/java/com/simbank/onboarding/domain/` 完全不出現 `org.springframework`、`jakarta.persistence`、`org.apache.kafka` imports；驗證器會把任何符合項目視為 DIP 失敗。
- 將 legacy 行為拆到 domain 物件、測試或文件時，務必保留 `BR-001`..`BR-004` 標記，才能讓驗收產物維持可追溯性。
- Legacy 相容契約是字串型：`openAccount` 回傳值只能是 `ERR_ID`、`ERR_DUPLICATE`、`ERR_KYC_FAIL`、`ERR_SYSTEM` 或 `OK:<account>`；測試或轉接層必須精確比對。
- 這個 legacy 檔案刻意展示的是要移除的壞味道，而不是可沿用的寫法：硬編碼機密、SQL 字串拼接、`DriverManager` 直接連線、靜默吞掉 SMS 失敗，以及過寬的 `catch (Exception)`。
- 共享的 `SimpleDateFormat("yyyyMMdd")` 欄位是刻意保留的缺陷；若要現代化這段流程，應改成 thread-safe 的作法。