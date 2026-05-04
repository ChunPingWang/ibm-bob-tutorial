# 專案程式撰寫規則（僅限非顯而易見資訊）

- 進行 PoC 驗證時要使用儲存庫根目錄路徑；`./poc-00/scripts/validate-all.sh` 會在內部切換到 `./poc-00`，若從 `poc-00/` 內部執行會讓腳本壞掉。
- 驗證器定義了預期的正式目錄結構，即使該結構目前尚未簽入：`src/main/java/com/simbank/onboarding/domain/`，其中 ports 在 `domain/port/`，value objects 在 `domain/vo/`。
- 請讓 domain 程式碼與基礎設施 imports 完全隔離（`org.springframework`、`jakarta.persistence`、`org.apache.kafka`），否則驗證器會回報 DIP 違規。
- 純 domain 測試預期必須在 5 秒內完成；若設計讓外部系統或厚重 wiring 進入 domain 測試，就會違反這個驗收門檻。
- 重構 legacy 流程時請保留商業規則識別碼 `BR-001`..`BR-004`，讓 ADR、feature 與 deliverables 能維持一致的追溯鏈。
- Legacy 的回傳契約是精確的字串：`ERR_ID`、`ERR_DUPLICATE`、`ERR_KYC_FAIL`、`ERR_SYSTEM` 與 `OK:<account>`。