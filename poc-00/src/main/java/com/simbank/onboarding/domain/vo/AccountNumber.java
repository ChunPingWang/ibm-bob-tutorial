package com.simbank.onboarding.domain.vo;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * BR-004: Account Number Value Object
 * Format: 004 + yyyyMMdd + 4-digit sequence (0000-9999)
 * Example: 004202605040001
 * Immutable value object.
 */
public final class AccountNumber {
    
    private static final String PREFIX = "004";
    private static final DateTimeFormatter DATE_FORMATTER =
        DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final int TOTAL_LENGTH = 15;
    
    private final String value;
    
    private AccountNumber(String value) {
        this.value = value;
    }
    
    /**
     * Generate account number with date string and sequence.
     * BR-004: Format is ACC + yyyyMMdd + 4-digit sequence
     *
     * @param dateString the date string in yyyyMMdd format
     * @param sequence the sequence number (0-9999)
     * @return generated AccountNumber
     * @throws IllegalArgumentException if sequence is out of range
     */
    public static AccountNumber generate(String dateString, int sequence) {
        if (sequence < 0 || sequence > 9999) {
            throw new IllegalArgumentException(
                "序號必須在 0-9999 之間，實際值: " + sequence
            );
        }
        
        String formatted = String.format("%s%s%04d",
            PREFIX,
            dateString,
            sequence
        );
        
        return new AccountNumber(formatted);
    }
    
    /**
     * Generate account number with LocalDate and sequence.
     * BR-004: Format is ACC + yyyyMMdd + 4-digit sequence
     *
     * @param date the date for account number generation
     * @param sequence the sequence number (0-9999)
     * @return generated AccountNumber
     * @throws IllegalArgumentException if sequence is out of range
     */
    public static AccountNumber generate(LocalDate date, int sequence) {
        return generate(date.format(DATE_FORMATTER), sequence);
    }
    
    /**
     * Create AccountNumber from existing string (e.g., from database).
     * 
     * @param value the account number string
     * @return AccountNumber instance
     * @throws IllegalArgumentException if format is invalid
     */
    public static AccountNumber of(String value) {
        if (value == null || value.length() != TOTAL_LENGTH) {
            throw new IllegalArgumentException(
                "帳號格式錯誤，必須為 15 碼"
            );
        }
        
        if (!value.startsWith(PREFIX)) {
            throw new IllegalArgumentException(
                "帳號必須以 " + PREFIX + " 開頭"
            );
        }
        
        return new AccountNumber(value);
    }
    
    public String getValue() {
        return value;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AccountNumber that)) return false;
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
