package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateOrganizationRequest;
import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Fase A del plan de "equipos de investigadores y organizaciones": alta manual y busqueda del
// catalogo de organizaciones (universidades, departamentos, institutos...). La afiliacion de
// experimentos/investigadores a una organizacion y su aprobacion son fases posteriores (B/C).
@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    public OrganizationService(OrganizationRepository organizationRepository, UserRepository userRepository) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public OrganizationDTO createOrganization(CreateOrganizationRequest request, String supabaseId) {
        Organization organization = new Organization(request.getName(), request.getType(),
                request.getCountryCode(), false);
        organization.setWebsite(request.getWebsite());

        if (request.getParentOrganizationId() != null) {
            Organization parent = organizationRepository.findById(request.getParentOrganizationId())
                    .orElseThrow(() -> new BadRequestException(ValidationMessages.ORGANIZACION_PADRE_NO_ENCONTRADA));
            organization.setParentOrganization(parent);
        }

        if (supabaseId != null) {
            userRepository.findBySupabaseId(supabaseId).ifPresent(organization::setCreatedBy);
        }

        Organization saved = organizationRepository.save(organization);
        return convertToDTO(saved);
    }

    public Page<OrganizationDTO> searchOrganizations(String query, Pageable pageable) {
        // Las retiradas (falsas o fusionadas) no se ofrecen: ni para afiliar ni para verificar.
        Page<Organization> page = (query == null || query.isBlank())
                ? organizationRepository.findByRetiredAtIsNull(pageable)
                : organizationRepository.findByRetiredAtIsNullAndNameContainingIgnoreCase(query.trim(), pageable);
        return page.map(OrganizationService::convertToDTO);
    }

    public OrganizationDTO getOrganization(Long id) {
        Organization organization = organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ORGANIZACION_NO_ENCONTRADA));
        return convertToDTO(organization);
    }

    static OrganizationDTO convertToDTO(Organization organization) {
        return new OrganizationDTO(
                organization.getId(),
                organization.getName(),
                organization.getType(),
                organization.getRorId(),
                organization.getParentOrganization() != null ? organization.getParentOrganization().getId() : null,
                organization.getCountryCode(),
                organization.getWebsite(),
                organization.isVerified(),
                organization.getLogoUpdatedAt());
    }
}
