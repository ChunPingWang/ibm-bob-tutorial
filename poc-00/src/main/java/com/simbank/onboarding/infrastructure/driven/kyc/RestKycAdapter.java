package com.simbank.onboarding.infrastructure.driven.kyc;

import com.simbank.onboarding.domain.port.KycVerificationPort;
import com.simbank.onboarding.domain.vo.KycVerificationResult;
import com.simbank.onboarding.domain.vo.NationalId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * REST implementation of KycVerificationPort.
 * DRIVEN adapter - calls external KYC service via HTTP.
 */
@Component
public class RestKycAdapter implements KycVerificationPort {
    
    private final RestTemplate restTemplate;
    private final String kycServiceUrl;
    
    public RestKycAdapter(
            RestTemplate restTemplate,
            @Value("${kyc.service.url}") String kycServiceUrl) {
        this.restTemplate = restTemplate;
        this.kycServiceUrl = kycServiceUrl;
    }
    
    /**
     * Alternative constructor with RestTemplateBuilder for production use.
     * Configures timeouts for resilience.
     */
    public RestKycAdapter(
            RestTemplateBuilder restTemplateBuilder,
            @Value("${kyc.service.url}") String kycServiceUrl) {
        this.restTemplate = restTemplateBuilder
            .setConnectTimeout(Duration.ofSeconds(3))
            .setReadTimeout(Duration.ofSeconds(3))
            .build();
        this.kycServiceUrl = kycServiceUrl;
    }
    
    @Override
    public KycVerificationResult verify(NationalId nationalId) {
        try {
            KycVerificationRequest request = new KycVerificationRequest(nationalId.value());
            
            KycVerificationResponse response = restTemplate.postForObject(
                kycServiceUrl,
                request,
                KycVerificationResponse.class
            );
            
            if (response == null) {
                return KycVerificationResult.fail("No response from KYC service");
            }
            
            // Map external API status to domain result
            if ("APPROVED".equals(response.getStatus())) {
                return KycVerificationResult.pass();
            } else {
                String reason = response.getReason() != null 
                    ? response.getReason() 
                    : "Verification failed";
                return KycVerificationResult.fail(reason);
            }
            
        } catch (Exception e) {
            // Handle any HTTP errors, timeouts, or connection issues
            return KycVerificationResult.fail("KYC service unavailable: " + e.getMessage());
        }
    }
}

// Made with Bob
