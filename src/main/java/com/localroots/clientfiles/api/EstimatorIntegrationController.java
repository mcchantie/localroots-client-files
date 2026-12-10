package com.localroots.clientfiles.api;

import com.localroots.clientfiles.attachment.EstimateQuoteAssignmentService;
import com.localroots.clientfiles.common.ApiException;
import com.localroots.clientfiles.attachment.QuoteRequestArchive;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/** Server-to-server entry point. Public quote callers never receive the integration key. */
@RestController
@RequestMapping("/api/internal/estimator/attachments")
public class EstimatorIntegrationController {
    private final EstimateQuoteAssignmentService assignments;
    private final QuoteRequestArchive archive;
    private final String apiKey;
    public EstimatorIntegrationController(EstimateQuoteAssignmentService assignments, QuoteRequestArchive archive,
        @Value("${ESTIMATOR_TO_CLIENT_FILES_API_KEY:}") String apiKey) {
        this.assignments=assignments;this.archive=archive;this.apiKey=apiKey;
    }
    @PostMapping("/{attachmentId}/quote-request")
    public EstimateQuoteAssignmentService.Response assignQuote(@PathVariable UUID attachmentId,
        @RequestHeader(value="X-Estimator-Key",required=false) String suppliedKey,
        @RequestHeader(value="X-Estimator-Tenant",required=false) String savedTenant,
        @Valid @RequestBody EstimateQuoteAssignmentService.Request body) {
        return assignments.assign(authenticate(suppliedKey, savedTenant),attachmentId,body);
    }

    @PostMapping("/quote-requests/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveRequest(@PathVariable UUID requestId,
        @RequestHeader(value="X-Estimator-Key",required=false) String suppliedKey,
        @RequestHeader(value="X-Estimator-Tenant",required=false) String savedTenant,
        @Valid @RequestBody QuoteRequestArchive.Request body) {
        archive.save(authenticate(suppliedKey, savedTenant), requestId, body);
    }

    private UUID authenticate(String suppliedKey, String savedTenant) {
        if(apiKey.length()<32) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Integration is not configured","Configure the Client Files Estimator integration key.");
        if(suppliedKey==null || !MessageDigest.isEqual(apiKey.getBytes(StandardCharsets.UTF_8),suppliedKey.getBytes(StandardCharsets.UTF_8)))
            throw new ApiException(HttpStatus.UNAUTHORIZED,"Invalid integration credentials","A valid Estimator service key is required.");
        try {return UUID.fromString(savedTenant);} catch(IllegalArgumentException | NullPointerException invalid) {
            throw new ApiException(HttpStatus.BAD_REQUEST,"Tenant is required","Send the tenant saved on the estimate.");
        }
    }
}
