package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.OrganizationVerificationDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OrganizationVerificationDocumentRepository
        extends JpaRepository<OrganizationVerificationDocument, Long> {
}
