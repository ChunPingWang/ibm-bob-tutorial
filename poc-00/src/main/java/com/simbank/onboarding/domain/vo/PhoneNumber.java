package com.simbank.onboarding.domain.vo;

import java.util.Objects;

/**
 * Phone Number Value Object
 * Validates Taiwan mobile phone format (09xxxxxxxx).
 * Immutable value object.
 */
public final class PhoneNumber {
    
    private final String value;
    
    private PhoneNumber(String value) {
        this.value = value;
    }
    
    /**
     * Factory method to create PhoneNumber with validation.
     * Taiwan mobile format: 09 followed by 8 digits.
     * 
     * @param value the phone number string
     * @return validated PhoneNumber instance
     * @throws IllegalArgumentException if validation fails
     */
    public static PhoneNumber of(String value) {
        if (value == null) {
            throw new IllegalArgumentException("手機號碼不可為 null");
        }
        
        // Remove whitespace and hyphens
        String cleaned = value.replaceAll("[\\s-]", "");
        
        // Taiwan mobile: starts with 09, total 10 digits
        if (!cleaned.matches("^09\\d{8}$")) {
            throw new IllegalArgumentException(
                "手機號碼格式錯誤，必須為 09 開頭的 10 碼數字"
            );
        }
        
        return new PhoneNumber(cleaned);
    }
    
    public String getValue() {
        return value;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PhoneNumber that)) return false;
        return Objects.equals(value, that.value);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(value);
    }
    
    @Override
    public String toString() {
        return value;
    }
}

// Made with Bob
