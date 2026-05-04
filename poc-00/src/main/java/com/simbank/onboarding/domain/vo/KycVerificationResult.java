package com.simbank.onboarding.domain.vo;

import java.time.Instant;
import java.util.Objects;

/**
 * BR-003: KYC Verification Result Value Object
 * Encapsulates the result of KYC (Know Your Customer) verification.
 * Immutable value object.
 */
public final class KycVerificationResult {
    
    private final KycStatus status;
    private final String reason;
    private final Instant verifiedAt;
    
    private KycVerificationResult(KycStatus status, String reason, Instant verifiedAt) {
        this.status = Objects.requireNonNull(status, "KYC status cannot be null");
        this.reason = reason;
        this.verifiedAt = Objects.requireNonNull(verifiedAt, "Verified timestamp cannot be null");
    }
    
    /**
     * Create a PASS result.
     */
    public static KycVerificationResult pass() {
        return new KycVerificationResult(KycStatus.PASS, null, Instant.now());
    }
    
    /**
     * Create a FAIL result with reason.
     */
    public static KycVerificationResult fail(String reason) {
        return new KycVerificationResult(KycStatus.FAIL, reason, Instant.now());
    }
    
    /**
     * Create a PENDING result.
     */
    public static KycVerificationResult pending() {
        return new KycVerificationResult(KycStatus.PENDING, null, Instant.now());
    }
    
    public boolean isPassed() {
        return status == KycStatus.PASS;
    }
    
    public boolean isFailed() {
        return status == KycStatus.FAIL;
    }
    
    public KycStatus getStatus() {
        return status;
    }
    
    public String getReason() {
        return reason;
    }
    
    public Instant getVerifiedAt() {
        return verifiedAt;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KycVerificationResult that)) return false;
        return status == that.status && 
               Objects.equals(reason, that.reason) && 
               Objects.equals(verifiedAt, that.verifiedAt);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(status, reason, verifiedAt);
    }
    
    @Override
    public String toString() {
        return "KycVerificationResult{" +
               "status=" + status +
               ", reason='" + reason + '\'' +
               ", verifiedAt=" + verifiedAt +
               '}';
    }
    
    /**
     * KYC verification status enum.
     */
    public enum KycStatus {
        PASS,
        FAIL,
        PENDING
    }
}

// Made with Bob
