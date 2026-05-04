package com.simbank.onboarding.domain.vo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for AccountNumber value object.
 * BR-004: Account number format generation.
 * These tests are INTENTIONALLY FAILING (TDD Red Phase).
 */
class AccountNumberTest {
    
    @Test
    @DisplayName("BR-004: 應產生正確格式的帳號 (004 + yyyyMMdd + 4位序號)")
    void should_generate_correct_format() {
        AccountNumber account = AccountNumber.generate("20260504", 1);
        assertEquals("004202605040001", account.getValue());
        
        AccountNumber account2 = AccountNumber.generate("20260504", 9999);
        assertEquals("004202605049999", account2.getValue());
        
        AccountNumber account3 = AccountNumber.generate(LocalDate.of(2026, 5, 4), 1);
        assertEquals("004202605040001", account3.getValue());
    }
    
    @Test
    @DisplayName("BR-004: 序號超出範圍應拋例外")
    void should_throw_when_sequence_outOfRange() {
        assertThrows(IllegalArgumentException.class,
            () -> AccountNumber.generate("20260504", -1));
        assertThrows(IllegalArgumentException.class,
            () -> AccountNumber.generate("20260504", 10000));
    }
    
    @Test
    @DisplayName("BR-004: 從字串建立時應驗證格式")
    void should_validate_format_when_createFromString() {
        AccountNumber valid = AccountNumber.of("004202605040001");
        assertEquals("004202605040001", valid.getValue());
        
        assertThrows(IllegalArgumentException.class,
            () -> AccountNumber.of("ACC202605040001")); // Wrong prefix
        assertThrows(IllegalArgumentException.class,
            () -> AccountNumber.of("00420260504001")); // Too short
        assertThrows(IllegalArgumentException.class,
            () -> AccountNumber.of(null));
    }
    
    @Test
    @DisplayName("BR-004: 相同值的 AccountNumber 應相等")
    void should_be_equal_when_sameValue() {
        AccountNumber acc1 = AccountNumber.generate("20260504", 1);
        AccountNumber acc2 = AccountNumber.of("004202605040001");
        assertEquals(acc1, acc2);
        assertEquals(acc1.hashCode(), acc2.hashCode());
    }
}

// Made with Bob
