package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationLogo;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationLogoRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// Logo de una organizacion. El logo es lo que hace creible una suplantacion, asi que solo puede
// ponerlo quien Epistelaris ha autorizado: un representante activo de una organizacion
// verificada. Un ADMIN de Epistelaris tambien puede cambiarlo o quitarlo (p. ej. ante una
// denuncia de la propia entidad).
//
// No se admite SVG: puede llevar scripts incrustados. El formato se detecta por la firma del
// fichero, no por la extension ni por el Content-Type que manda el navegador.
@Service
public class OrganizationLogoService {

    static final int MAX_LOGO_BYTES = 256 * 1024;

    private final OrganizationRepository organizationRepository;
    private final OrganizationLogoRepository logoRepository;
    private final OrganizationAdminRepository adminRepository;
    private final UserRepository userRepository;

    public OrganizationLogoService(OrganizationRepository organizationRepository,
                                   OrganizationLogoRepository logoRepository,
                                   OrganizationAdminRepository adminRepository,
                                   UserRepository userRepository) {
        this.organizationRepository = organizationRepository;
        this.logoRepository = logoRepository;
        this.adminRepository = adminRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public OrganizationDTO uploadLogo(Long organizationId, byte[] contenido, String supabaseId) {
        Organization organization = findOrganization(organizationId);
        checkCanManage(organization, supabaseId);

        if (contenido == null || contenido.length == 0) {
            throw new BadRequestException(ValidationMessages.LOGO_OBLIGATORIO);
        }
        if (contenido.length > MAX_LOGO_BYTES) {
            throw new BadRequestException(ValidationMessages.LOGO_DEMASIADO_GRANDE);
        }
        String contentType = detectImageType(contenido);
        if (contentType == null) {
            throw new BadRequestException(ValidationMessages.LOGO_FORMATO_NO_ADMITIDO);
        }

        logoRepository.save(new OrganizationLogo(organizationId, contentType, contenido));
        organization.setLogoUpdatedAt(LocalDateTime.now());
        return OrganizationService.convertToDTO(organizationRepository.save(organization));
    }

    @Transactional
    public OrganizationDTO deleteLogo(Long organizationId, String supabaseId) {
        Organization organization = findOrganization(organizationId);
        checkCanManage(organization, supabaseId);

        if (logoRepository.existsById(organizationId)) {
            logoRepository.deleteById(organizationId);
        }
        organization.setLogoUpdatedAt(null);
        return OrganizationService.convertToDTO(organizationRepository.save(organization));
    }

    // Publico: lo pide la pagina de invitacion antes de que el participante tenga cuenta.
    public OrganizationLogo getLogo(Long organizationId) {
        return logoRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.LOGO_NO_ENCONTRADO));
    }

    private void checkCanManage(Organization organization, String supabaseId) {
        User usuario = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (usuario.getRole() == UserRole.ADMIN) {
            return;
        }
        if (!organization.isVerified()) {
            throw new ForbiddenException(ValidationMessages.LOGO_ORGANIZACION_NO_VERIFICADA);
        }
        boolean esRepresentante = adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                organization.getId(), supabaseId, OrganizationAdminStatus.ACTIVE);
        if (!esRepresentante) {
            throw new ForbiddenException(ValidationMessages.LOGO_SOLO_REPRESENTANTES);
        }
    }

    // PNG, JPEG o WebP por su firma de bytes; null para cualquier otra cosa.
    static String detectImageType(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "image/png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private Organization findOrganization(Long organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ORGANIZACION_NO_ENCONTRADA));
    }
}
