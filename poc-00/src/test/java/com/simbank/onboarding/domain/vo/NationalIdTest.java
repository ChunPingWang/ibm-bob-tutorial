package com.simbank.onboarding.domain.vo;

import com.simbank.onboarding.domain.exception.InvalidNationalIdException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for NationalId value object.
 * BR-001: National ID format validation.
 * These tests are INTENTIONALLY FAILING (TDD Red Phase).
 */
class NationalIdTest {
    
    @Test
    @DisplayName("BR-001: 非 10 碼應拋 InvalidNationalIdException")
    void should_throw_when_not10Digits() {
        assertThrows(InvalidNationalIdException.class, () -> NationalId.of("123"));
        assertThrows(InvalidNationalIdException.class, () -> NationalId.of("12345678901"));
        assertThrows(InvalidNationalIdException.class, () -> NationalId.of(""));
    }
    
    @Test
    @DisplayName("BR-001: null 值應拋 InvalidNationalIdException")
    void should_throw_when_null() {
        assertThrows(InvalidNationalIdException.class, () -> NationalId.of(null));
    }
    
    @Test
    @DisplayName("BR-001: 有效的 10 碼身分證應成功建立")
    void should_create_when_valid10Digits() {
        NationalId id = NationalId.of("1234567890");
        assertNotNull(id);
        assertEquals("1234567890", id.getValue());
    }
    
    @Test
    @DisplayName("BR-001: 相同值的 NationalId 應相等")
    void should_be_equal_when_sameValue() {
        NationalId id1 = NationalId.of("1234567890");
        NationalId id2 = NationalId.of("1234567890");
        assertEquals(id1, id2);
        assertEquals(id1.hashCode(), id2.hashCode());
    }
}

// Made with Bob
