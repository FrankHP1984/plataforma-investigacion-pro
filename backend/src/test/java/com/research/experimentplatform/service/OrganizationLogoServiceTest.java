package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationAdminStatus;
import com.research.experimentplatform.model.OrganizationLogo;
import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.OrganizationAdminRepository;
import com.research.experimentplatform.repository.OrganizationLogoRepository;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// El logo solo lo pone quien Epistelaris ha autorizado: es lo que hace creible una suplantacion.
@ExtendWith(MockitoExtension.class)
class OrganizationLogoServiceTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private OrganizationLogoRepository logoRepository;
    @Mock
    private OrganizationAdminRepository adminRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OrganizationLogoService service;

    private User ana;
    private Organization ucm;

    @BeforeEach
    void setUp() {
        ana = new User("supa-ana", "ana@ucm.es", UserRole.RESEARCHER);
        ucm = new Organization("Universidad Complutense de Madrid", OrganizationType.UNIVERSITY, "ES", true);
        ucm.setId(50L);
        lenient().when(organizationRepository.findById(50L)).thenReturn(Optional.of(ucm));
        lenient().when(organizationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(userRepository.findBySupabaseId("supa-ana")).thenReturn(Optional.of(ana));
    }

    private void anaEsRepresentante(boolean es) {
        when(adminRepository.existsByOrganizationIdAndUserSupabaseIdAndStatus(
                50L, "supa-ana", OrganizationAdminStatus.ACTIVE)).thenReturn(es);
    }

    @Test
    void upload_representanteActivo_guardaElLogoYSuVersion() {
        anaEsRepresentante(true);

        OrganizationDTO dto = service.uploadLogo(50L, PNG, "supa-ana");

        ArgumentCaptor<OrganizationLogo> logo = ArgumentCaptor.forClass(OrganizationLogo.class);
        verify(logoRepository).save(logo.capture());
        assertEquals("image/png", logo.getValue().getContentType());
        assertNotNull(dto.logoUpdatedAt());
    }

    @Test
    void upload_sinSerRepresentante_lanzaForbidden() {
        anaEsRepresentante(false);

        assertThrows(ForbiddenException.class, () -> service.uploadLogo(50L, PNG, "supa-ana"));
        verify(logoRepository, never()).save(any());
    }

    @Test
    void upload_organizacionNoVerificada_lanzaForbidden() {
        ucm.setVerified(false);

        assertThrows(ForbiddenException.class, () -> service.uploadLogo(50L, PNG, "supa-ana"));
        verify(logoRepository, never()).save(any());
    }

    @Test
    void upload_adminDeEpistelaris_puedeAunqueNoSeaRepresentante() {
        User admin = new User("supa-admin", "revision@epistelaris.com", UserRole.ADMIN);
        when(userRepository.findBySupabaseId("supa-admin")).thenReturn(Optional.of(admin));

        service.uploadLogo(50L, PNG, "supa-admin");

        verify(logoRepository).save(any());
    }

    @Test
    void upload_svg_seRechazaAunqueLoMandeUnRepresentante() {
        anaEsRepresentante(true);
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);

        assertThrows(BadRequestException.class, () -> service.uploadLogo(50L, svg, "supa-ana"));
        verify(logoRepository, never()).save(any());
    }

    @Test
    void upload_demasiadoGrande_lanzaBadRequest() {
        anaEsRepresentante(true);
        byte[] enorme = new byte[OrganizationLogoService.MAX_LOGO_BYTES + 1];
        System.arraycopy(PNG, 0, enorme, 0, PNG.length);

        assertThrows(BadRequestException.class, () -> service.uploadLogo(50L, enorme, "supa-ana"));
    }

    @Test
    void delete_quitaElLogoYSuVersion() {
        anaEsRepresentante(true);
        ucm.setLogoUpdatedAt(java.time.LocalDateTime.now());
        when(logoRepository.existsById(50L)).thenReturn(true);

        OrganizationDTO dto = service.deleteLogo(50L, "supa-ana");

        verify(logoRepository).deleteById(50L);
        assertNull(dto.logoUpdatedAt());
    }

    @Test
    void detectImageType_reconoceLosFormatosAdmitidos() {
        assertEquals("image/png", OrganizationLogoService.detectImageType(PNG));
        assertEquals("image/jpeg", OrganizationLogoService.detectImageType(
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}));
        assertEquals("image/webp", OrganizationLogoService.detectImageType(
                "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.US_ASCII)));
        assertNull(OrganizationLogoService.detectImageType("GIF89a".getBytes(StandardCharsets.US_ASCII)));
    }
}
