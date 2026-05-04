# 專案架構規則（僅限非顯而易見資訊）

- 目前 checkout 的狀態是 PoC 骨架；架構目標來自 `poc-00/scripts/validate-all.sh`，而不是已實作完成的 `src/` 專案樹。
- 驗證器的成功條件假設採用 DDD／六角形拆分：`src/main/java/com/simbank/onboarding/domain/` 放純 domain 程式碼，`domain/port/` 放 driven ports，`domain/vo/` 放 value objects。
- 其中一個架構門檻是文字掃描而非編譯規則：只要 domain import 出現 `org.springframework`、`jakarta.persistence` 或 `org.apache.kafka`，就會被視為 DIP 違規。
- 另一個門檻是效能驗收：domain 範圍測試必須在 5 秒內完成，因此架構規劃必須讓 domain logic 與 I/O、framework startup 保持隔離。
- 在拆解 legacy `openAccount` 流程時，請把 `BR-001`..`BR-004` 視為穩定識別碼；驗證故事預期這些標記能從 legacy 規則一路追溯到未來的 ADR、feature 與 deliverables。
- Legacy 服務的行為契約是以字串回傳而不是例外型別表達，因此遷移規劃必須明確處理 `ERR_*` 與 `OK:<account>` 的相容策略。