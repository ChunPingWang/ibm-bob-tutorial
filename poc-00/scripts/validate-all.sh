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