package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.dto.ComplianceMatrixDTO;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.ComplianceEvaluationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ComplianceEvaluationController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = {SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class}))
@Import(WebMvcTestSecurityConfig.class)
class ComplianceEvaluationControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean ComplianceEvaluationService service;

    @Test
    void createsEvaluationAndReturnsExplicitDisclaimer() throws Exception {
        when(service.create(eq(7L), any(), eq("editor"))).thenReturn(matrix());

        mockMvc.perform(post("/api/experiments/7/compliance-evaluations")
                        .with(TestAuth.researcher("editor"))
                        .contentType("application/json")
                        .content("{\"protocolVersionId\":12,\"standardDefinitionId\":20}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.standardCode").value("SPIRIT_2025"))
                .andExpect(jsonPath("$.assessmentDisclaimer").value(org.hamcrest.Matchers.containsString("no certifica")));
    }

    @Test
    void exportsCsvAsAttachment() throws Exception {
        when(service.exportCsv(7L, 40L, "editor")).thenReturn("item_code,status\n1,PENDING\n");

        mockMvc.perform(get("/api/experiments/7/compliance-evaluations/40/export.csv")
                        .with(TestAuth.researcher("editor")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=matriz-evidencia-40.csv"))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PENDING")));
    }

    @Test
    void rejectsUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/experiments/7/compliance-evaluations"))
                .andExpect(status().isForbidden());
    }

    private ComplianceMatrixDTO matrix() {
        return new ComplianceMatrixDTO(40L, 7L, 12L, 20L, "SPIRIT_2025", "2025", 1,
                null, true, "Initial", "editor", LocalDateTime.now(),
                ComplianceEvaluationService.DISCLAIMER, List.of());
    }

    private static <T> T eq(T value) { return org.mockito.ArgumentMatchers.eq(value); }
}
