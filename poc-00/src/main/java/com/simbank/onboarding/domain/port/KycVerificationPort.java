package com.simbank.onboarding.domain.port;

import com.simbank.onboarding.domain.vo.KycVerificationResult;
import com.simbank.onboarding.domain.vo.NationalId;

/**
 * Port for KYC (Know Your Customer) verification.
 * BR-003: External KYC verification service.
 * This is a DRIVEN port - implemented by infrastructure layer.
 */
public interface KycVerificationPort {
    
    /**
     * Verify customer identity through external KYC service.
     * BR-003: Must pass KYC verification to open account.
     * 
     * @param nationalId the national ID to verify
     * @return verification result (PASS, FAIL, or PENDING)
     * @throws com.simbank.onboarding.domain.exception.KycVerificationFailedException 
     *         if external service is unavailable
     */
    KycVerificationResult verify(NationalId nationalId);
}

// Made with Bob
