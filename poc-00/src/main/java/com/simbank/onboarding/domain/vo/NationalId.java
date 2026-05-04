package com.simbank.onboarding.domain.vo;

import com.simbank.onboarding.domain.exception.InvalidNationalIdException;

/**
 * BR-001: National ID Value Object
 * Validates Taiwan national ID format (10 digits).
 * Immutable value object implemented as Java 17 Record.
 */
public record NationalId(String value) {
    
    /**
     * Compact constructor with validation.
     * BR-001: Must be exactly 10 characters (1 letter + 9 digits for Taiwan format).
     *
     * @throws InvalidNationalIdException if validation fails
     */
    public NationalId {
        if (value == null) {
            throw new InvalidNationalIdException("身分證字號不可為 null");
        }
        
        // Validate format: 1 letter + 9 digits (Taiwan national ID format)
        // or 10 digits (legacy format for backward compatibility)
        if (!value.matches("[A-Z]\\d{9}") && !value.matches("\\d{10}")) {
            throw new InvalidNationalIdException(
                String.format("身分證字號必須為 10 碼，實際長度: %d", value.length())
            );
        }
    }
    
    /**
     * Factory method to create NationalId with validation.
     *
     * @param value the national ID string
     * @return validated NationalId instance
     * @throws InvalidNationalIdException if validation fails
     */
    public static NationalId of(String value) {
        return new NationalId(value);
    }
    
    /**
     * Get the national ID value.
     *
     * @return the national ID string
     */
    public String getValue() {
        return value;
    }
    
    @Override
    public String toString() {
        return value;
    }
}

// Made with Bob
