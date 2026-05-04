# 專案文件規則（僅限非顯而易見資訊）

- 儲存庫中大多數目錄目前都只是骨架：實際已簽入、可作為依據的內容只有 `poc-00/legacy/CustomerOnboardingService.java` 與 `poc-00/scripts/validate-all.sh`，而 `analysis/`、`design/`、`deliverables/` 目前為空。
- 請把 `poc-00/scripts/validate-all.sh` 視為預期產物與驗證流程的唯一正典來源；它引用了目前 checkout 中尚不存在的檔案與 Maven 目標。
- 驗證器隱含的架構是 DDD 加六角形分層，位置在 `src/main/java/com/simbank/onboarding/domain/`；這個資訊只能從腳本得知，無法從現有目錄樹直接看出。
- `BR-001`..`BR-004` 是 legacy 服務中唯一具體可見的商業規則識別碼；後續文件若描述流程，應沿用這組命名以維持追溯性。
- Legacy 服務中的狀態字串（`ERR_ID`、`ERR_DUPLICATE`、`ERR_KYC_FAIL`、`ERR_SYSTEM`、`OK:<account>`）屬於對外可觀察契約；若要撰寫行為說明，必須原樣記錄。