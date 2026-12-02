package com.localroots.clientfiles.attachment;

import com.localroots.clientfiles.common.ApiException;
import com.localroots.clientfiles.contact.ContactService;
import com.localroots.clientfiles.storage.S3StorageService;
import jakarta.persistence.EntityManager;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class QuoteRequestArchive {
    private static final String SOURCE = "ESTIMATOR";
    private static final String DESCRIPTION = "Formal quote request submitted from an estimate link";

    private final AttachmentRepository attachments;
    private final ContactService contacts;
    private final S3StorageService storage;
    private final EntityManager entityManager;

    public QuoteRequestArchive(AttachmentRepository attachments, ContactService contacts, S3StorageService storage,
            EntityManager entityManager) {
        this.attachments = attachments;
        this.contacts = contacts;
        this.storage = storage;
        this.entityManager = entityManager;
    }

    public record Request(@NotNull UUID estimateId, UUID contactId, @NotBlank @Size(max = 16000) String summary) {}

    @Transactional
    public void save(UUID tenantId, UUID requestId, Request request) {
        var existing = attachments.findByIdAndTenantId(requestId, tenantId);
        if (existing.isPresent()) {
            var attachment = existing.get();
            if (request.estimateId().equals(attachment.getEstimateId())
                    && SOURCE.equals(attachment.getSourceSystem()) && DESCRIPTION.equals(attachment.getDescription())
                    && attachment.getStatus() == AttachmentStatus.READY) {
                return;
            }
            throw new ApiException(HttpStatus.CONFLICT, "Request file conflict", "An attachment already uses this request ID.");
        }

        UUID contactId = request.contactId();
        if (contactId != null) {
            contacts.get(tenantId, contactId);
        }
        byte[] content = request.summary().getBytes(StandardCharsets.UTF_8);
        String fileName = "Quote request - " + requestId + ".txt";
        String key = storage.buildAttachmentKey(tenantId, contactId, requestId, AttachmentCategory.QUOTES, fileName);
        var attachment = AttachmentEntity.pending(requestId, tenantId, contactId, request.estimateId(), null,
                AttachmentCategory.QUOTES, AttachmentFileKind.DOCUMENT, fileName, fileName,
                storage.canonicalContentType("text/plain"), content.length, null, storage.bucket(), key,
                SOURCE, DESCRIPTION, null, null);

        // Claim the attachment ID before uploading so concurrent deliveries cannot overwrite the same object.
        entityManager.persist(attachment);
        entityManager.flush();
        attachment.markReady(content.length, storage.putText(key, content));
    }
}
