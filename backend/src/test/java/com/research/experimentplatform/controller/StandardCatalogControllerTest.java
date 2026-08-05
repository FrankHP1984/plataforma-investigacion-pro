package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.dto.StandardDefinitionDTO;
import com.research.experimentplatform.dto.StandardItemDTO;
import com.research.experimentplatform.model.StandardDefinitionStatus;
import com.research.experimentplatform.model.StandardItemSeverity;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.StandardCatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = StandardCatalogController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = {SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class}))
@Import(WebMvcTestSecurityConfig.class)
class StandardCatalogControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean StandardCatalogService catalogService;

    @Test
    void researcherCanListActiveCatalog() throws Exception {
        when(catalogService.list(true)).thenReturn(List.of(definition()));

        mockMvc.perform(get("/api/standards").with(TestAuth.researcher("supa-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("SPIRIT_2025"))
                .andExpect(jsonPath("$[0].itemCount").value(34));

        verify(catalogService).list(true);
    }

    @Test
    void queryCanRequestAllVersions() throws Exception {
        mockMvc.perform(get("/api/standards?activeOnly=false")
                        .with(TestAuth.researcher("supa-1")))
                .andExpect(status().isOk());

        verify(catalogService).list(false);
    }

    @Test
    void itemEndpointPreservesStableCode() throws Exception {
        when(catalogService.getItem(1L, "21")).thenReturn(item());

        mockMvc.perform(get("/api/standards/1/items/21")
                        .with(TestAuth.researcher("supa-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCode").value("21"))
                .andExpect(jsonPath("$.defaultSeverity").value("CRITICAL"));
    }

    private StandardDefinitionDTO definition() {
        return new StandardDefinitionDTO(1L, "SPIRIT_2025", "SPIRIT", "2025",
                LocalDate.of(2025, 4, 28), "https://doi.org/10.1136/bmj-2024-081477",
                "Protocolos", StandardDefinitionStatus.ACTIVE, null,
                Instant.parse("2026-08-03T22:00:00Z"), "reviewer", 34);
    }

    private StandardItemDTO item() {
        return new StandardItemDTO(2L, 1L, "21", "Aleatorización", "Resumen", "Razón",
                "Métodos", "Especificación", StandardItemSeverity.CRITICAL,
                "https://doi.org/10.1136/bmj-2024-081477", 21);
    }
}
