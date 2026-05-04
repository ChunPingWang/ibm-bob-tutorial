package com.simbank.onboarding.infrastructure.driving.rest;

import com.simbank.onboarding.application.OnboardingApplicationService;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for onboarding API.
 * DRIVING adapter - receives requests from external clients.
 * Stub implementation - to be completed in STEP 4.
 */
@RestController
@RequestMapping("/api/v1/applications")
public class OnboardingController {
    
    private final OnboardingApplicationService applicationService;
    
    public OnboardingController(OnboardingApplicationService applicationService) {
        this.applicationService = applicationService;
    }
    
    /**
     * Submit new onboarding application.
     * POST /api/v1/applications
     * 
     * @param request the application request
     * @return the created application response
     */
    @PostMapping
    public Object submitApplication(@RequestBody Object request) {
        // TODO: STEP 4 - Implement REST endpoint
        // 1. Validate request
        // 2. Call application service
        // 3. Map to response DTO
        // 4. Return HTTP 201 Created
        throw new UnsupportedOperationException("Pending: STEP 4");
    }
    
    /**
     * Get application by ID.
     * GET /api/v1/applications/{id}
     * 
     * @param id the application ID
     * @return the application response
     */
    @GetMapping("/{id}")
    public Object getApplication(@PathVariable String id) {
        // TODO: STEP 4 - Implement GET endpoint
        throw new UnsupportedOperationException("Pending: STEP 4");
    }
}

// Made with Bob
