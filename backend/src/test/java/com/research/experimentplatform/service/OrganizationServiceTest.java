package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.CreateOrganizationRequest;
import com.research.experimentplatform.dto.OrganizationDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Organization;
import com.research.experimentplatform.model.OrganizationType;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.OrganizationRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private UserRepository userRepository;

    private OrganizationService organizationService;

    @BeforeEach
    void setUp() {
        organizationService = new OrganizationService(organizationRepository, userRepository);
    }

    private static Organization withId(Organization organization, Long id) {
        organization.setId(id);
        return organization;
    }

    @Test
    void createOrganization_altaManual_quedaSinVerificarYSinRorId() {
        CreateOrganizationRequest request = new CreateOrganizationRequest();
        request.setName("Instituto de Investigación Ficticio");
        request.setType(OrganizationType.INSTITUTE);
        request.setCountryCode("ES");

        User user = new User("supabase-1", "investigador@example.com", UserRole.RESEARCHER);
        when(userRepository.findBySupabaseId("supabase-1")).thenReturn(Optional.of(user));
        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0), 1L));

        OrganizationDTO dto = organizationService.createOrganization(request, "supabase-1");

        assertEquals("Instituto de Investigación Ficticio", dto.name());
        assertEquals(OrganizationType.INSTITUTE, dto.type());
        assertFalse(dto.verified());
        assertEquals(null, dto.rorId());
    }

    @Test
    void createOrganization_conPadreInexistente_lanzaBadRequest() {
        CreateOrganizationRequest request = new CreateOrganizationRequest();
        request.setName("Departamento de Psicología");
        request.setType(OrganizationType.DEPARTMENT);
        request.setParentOrganizationId(999L);

        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class,
                () -> organizationService.createOrganization(request, "supabase-1"));
    }

    @Test
    void getOrganization_inexistente_lanzaResourceNotFound() {
        when(organizationRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> organizationService.getOrganization(42L));
    }

    @Test
    void getOrganization_existente_devuelveDatosDelCatalogoPrecargado() {
        Organization organization = withId(
                new Organization("Universidad Complutense de Madrid", OrganizationType.UNIVERSITY, "ES", true), 5L);
        organization.setRorId("02p0gd045");
        organization.setWebsite("https://www.ucm.es");
        when(organizationRepository.findById(5L)).thenReturn(Optional.of(organization));

        OrganizationDTO dto = organizationService.getOrganization(5L);

        assertEquals("Universidad Complutense de Madrid", dto.name());
        assertEquals("02p0gd045", dto.rorId());
        assertEquals(true, dto.verified());
    }
}
