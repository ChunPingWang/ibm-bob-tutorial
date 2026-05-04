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