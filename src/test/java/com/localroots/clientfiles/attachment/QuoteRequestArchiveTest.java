package com.localroots.clientfiles.attachment;

import com.localroots.clientfiles.contact.ContactService;
import com.localroots.clientfiles.storage.S3StorageService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.*;

class QuoteRequestArchiveTest {
    @Test
    void storesTheRequestAsAReadableQuoteFileAndDoesNotUploadAgainOnRetry() {
        var attachments = mock(AttachmentRepository.class);
        var contacts = mock(ContactService.class);
        var storage = mock(S3StorageService.class);
        var entities = mock(EntityManager.class);
        var archive = new QuoteRequestArchive(attachments, contacts, storage, entities);
        UUID tenant = UUID.randomUUID(), requestId = UUID.randomUUID(), contact = UUID.randomUUID(), estimate = UUID.randomUUID();
        String text = "Quote requested: 3 CY compost and core aeration";
        var request = new QuoteRequestArchive.Request(estimate, contact, text);
        when(storage.buildAttachmentKey(eq(tenant), eq(contact), eq(requestId), eq(AttachmentCategory.QUOTES), anyString()))
                .thenReturn("request.txt");
        when(storage.canonicalContentType("text/plain")).thenReturn("text/plain; charset=utf-8");

        archive.save(tenant, requestId, request);
        var capture = ArgumentCaptor.forClass(AttachmentEntity.class);
        verify(entities).persist(capture.capture());
        var attachment = capture.getValue();
        assertEquals(requestId, attachment.getId());
        assertEquals(estimate, attachment.getEstimateId());
        assertEquals(contact, attachment.getContactId());
        assertEquals(AttachmentCategory.QUOTES, attachment.getCategory());
        assertEquals(AttachmentStatus.READY, attachment.getStatus());
        verify(contacts).get(tenant, contact);

        when(attachments.findByIdAndTenantId(requestId, tenant)).thenReturn(Optional.of(attachment));
        archive.save(tenant, requestId, request);
        verify(storage).putText(eq("request.txt"), aryEq(text.getBytes(StandardCharsets.UTF_8)));
    }
}
