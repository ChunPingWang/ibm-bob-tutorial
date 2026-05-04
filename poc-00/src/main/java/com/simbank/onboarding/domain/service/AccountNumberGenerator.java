package com.simbank.onboarding.domain.service;

import com.simbank.onboarding.domain.vo.AccountNumber;

import java.time.LocalDate;

/**
 * Domain Service: Account Number Generator
 * BR-004: Generates unique account numbers in format 004+yyyyMMdd+4-digit sequence.
 */
public class AccountNumberGenerator {
    
    /**
     * Generate unique account number for today.
     * BR-004: Format is 004 + yyyyMMdd + 4-digit sequence (0000-9999).
     * 
     * @return generated AccountNumber
     */
    public AccountNumber generate() {
        // TODO: STEP 4 - Implement sequence generation logic
        // Should query repository for max sequence of today and increment
        throw new UnsupportedOperationException("Pending: STEP 4");
    }
    
    /**
     * Generate account number for specific date and sequence.
     * Used for testing and specific scenarios.
     * 
     * @param date the date for account number
     * @param sequence the sequence number (0-9999)
     * @return generated AccountNumber
     */
    public AccountNumber generate(LocalDate date, int sequence) {
        return AccountNumber.generate(date, sequence);
    }
}

// Made with Bob
