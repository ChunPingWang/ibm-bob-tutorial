package com.simbank.onboarding.infrastructure.driven.kyc;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.simbank.onboarding.domain.vo.KycVerificationResult;
import com.simbank.onboarding.domain.vo.KycVerificationResult.KycStatus;
import com.simbank.onboarding.domain.vo.NationalId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test RestKycAdapter using WireMock to mock external HTTP service.
 * No @SpringBootTest - lightweight unit test.
 */
class RestKycAdapterTest {
    
    private WireMockServer wireMockServer;
    private RestKycAdapter adapter;
    private RestKycAdapter adapterWithTimeout;
    
    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(WireMockConfiguration.options().port(8089));
        wireMockServer.start();
        
        // Adapter without timeout for most tests
        RestTemplate restTemplate = new RestTemplate();
        adapter = new RestKycAdapter(restTemplate, "http://localhost:8089/kyc/verify");
        
        // Adapter with short timeout for timeout test
        RestTemplate restTemplateWithTimeout = new RestTemplateBuilder()
            .setConnectTimeout(Duration.ofSeconds(1))
            .setReadTimeout(Duration.ofSeconds(1))
            .build();
        adapterWithTimeout = new RestKycAdapter(restTemplateWithTimeout, "http://localhost:8089/kyc/verify");
    }
    
    @AfterEach
    void tearDown() {
        if (wireMockServer != null && wireMockServer.isRunning()) {
            wireMockServer.stop();
        }
    }
    
    @Test
    void should_return_approved_when_kyc_passes() {
        // Given: KYC service returns APPROVED
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"status\":\"APPROVED\",\"reason\":\"Identity verified\"}")));
        
        // When: verify is called
        KycVerificationResult result = adapter.verify(new NationalId("1234567890"));
        
        // Then: result should be PASS
        assertEquals(KycStatus.PASS, result.getStatus());
        assertTrue(result.isPassed());
        assertNull(result.getReason()); // pass() doesn't set reason
    }
    
    @Test
    void should_return_rejected_when_kyc_fails() {
        // Given: KYC service returns REJECTED
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"status\":\"REJECTED\",\"reason\":\"Invalid identity document\"}")));
        
        // When: verify is called
        KycVerificationResult result = adapter.verify(new NationalId("9876543210"));
        
        // Then: result should be FAIL
        assertEquals(KycStatus.FAIL, result.getStatus());
        assertTrue(result.isFailed());
        assertEquals("Invalid identity document", result.getReason());
    }
    
    @Test
    void should_return_rejected_when_service_unavailable() {
        // Given: KYC service returns 500 error
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(500)
                .withBody("Internal Server Error")));
        
        // When: verify is called
        KycVerificationResult result = adapter.verify(new NationalId("1112223334"));
        
        // Then: result should be FAIL due to service error
        assertEquals(KycStatus.FAIL, result.getStatus());
        assertTrue(result.isFailed());
        assertTrue(result.getReason().contains("KYC service unavailable"));
    }
    
    @Test
    void should_return_rejected_when_service_timeout() {
        // Given: KYC service has fixed delay causing timeout
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withFixedDelay(3000) // 3 second delay, longer than 1 second timeout
                .withHeader("Content-Type", "application/json")
                .withBody("{\"status\":\"APPROVED\"}")));
        
        // When: verify is called with adapter that has timeout configured
        KycVerificationResult result = adapterWithTimeout.verify(new NationalId("4445556667"));
        
        // Then: result should be FAIL due to timeout
        assertEquals(KycStatus.FAIL, result.getStatus());
        assertTrue(result.isFailed());
        assertTrue(result.getReason().contains("KYC service unavailable"));
    }
    
    @Test
    void should_return_rejected_when_response_is_null() {
        // Given: KYC service returns empty response
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("")));
        
        // When: verify is called
        KycVerificationResult result = adapter.verify(new NationalId("7778889990"));
        
        // Then: result should be FAIL
        assertEquals(KycStatus.FAIL, result.getStatus());
        assertTrue(result.isFailed());
        assertTrue(result.getReason().contains("No response from KYC service") || 
                   result.getReason().contains("KYC service unavailable"));
    }
    
    @Test
    void should_handle_approved_without_reason() {
        // Given: KYC service returns APPROVED without reason field
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"status\":\"APPROVED\"}")));
        
        // When: verify is called
        KycVerificationResult result = adapter.verify(new NationalId("1231231234"));
        
        // Then: result should be PASS
        assertEquals(KycStatus.PASS, result.getStatus());
        assertTrue(result.isPassed());
    }
    
    @Test
    void should_handle_rejected_without_reason() {
        // Given: KYC service returns REJECTED without reason field
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"status\":\"REJECTED\"}")));
        
        // When: verify is called
        KycVerificationResult result = adapter.verify(new NationalId("4564564567"));
        
        // Then: result should be FAIL with default reason
        assertEquals(KycStatus.FAIL, result.getStatus());
        assertTrue(result.isFailed());
        assertEquals("Verification failed", result.getReason());
    }
    
    @Test
    void should_send_correct_request_body() {
        // Given: KYC service is ready
        wireMockServer.stubFor(post("/kyc/verify")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"status\":\"APPROVED\"}")));
        
        // When: verify is called
        adapter.verify(new NationalId("7897897890"));
        
        // Then: request should contain nationalId
        wireMockServer.verify(postRequestedFor(urlEqualTo("/kyc/verify"))
            .withRequestBody(containing("7897897890")));
    }
}

// Made with Bob