package com.localroots.clientfiles.contact;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContactRepository extends JpaRepository<ContactEntity, UUID>, JpaSpecificationExecutor<ContactEntity> {
    Optional<ContactEntity> findByIdAndTenantId(UUID id, UUID tenantId);
    @Query("""
            select c from ContactEntity c
            where c.tenantId = :tenantId and (c.normalizedPhone = :phone or c.normalizedEmail = :email)
            """)
    List<ContactEntity> findForEstimateQuote(UUID tenantId, String phone, String email, Pageable page);

    boolean existsByIdAndTenantId(UUID id, UUID tenantId);
    boolean existsByTenantIdAndNormalizedPhone(UUID tenantId, String normalizedPhone);
    boolean existsByTenantIdAndNormalizedEmail(UUID tenantId, String normalizedEmail);
}
