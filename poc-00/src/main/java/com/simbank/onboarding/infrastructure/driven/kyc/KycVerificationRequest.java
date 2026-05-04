package com.simbank.onboarding.infrastructure.driven.kyc;

/**
 * DTO for KYC verification request to external service.
 */
public class KycVerificationRequest {
    private String nationalId;

    public KycVerificationRequest() {
    }

    public KycVerificationRequest(String nationalId) {
        this.nationalId = nationalId;
    }

    public String getNationalId() {
        return nationalId;
    }

    public void setNationalId(String nationalId) {
        this.nationalId = nationalId;
    }
}

// Made with Bob