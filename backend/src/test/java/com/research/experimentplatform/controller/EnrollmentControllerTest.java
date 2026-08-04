package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.model.EnrollmentStatus;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.EnrollmentService;
import com.research.experimentplatform.service.ConsentWithdrawalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = EnrollmentController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = { SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class }))
@Import(WebMvcTestSecurityConfig.class)
class EnrollmentControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private EnrollmentService enrollmentService;
    @MockitoBean
    private ConsentWithdrawalService consentWithdrawalService;

    private static final String SUPA_ID = "supa-part";

    @Test
    void getEnrollment_esPublico_devuelve200() throws Exception {
        mockMvc.perform(get("/api/enrollments/1"))
                .andExpect(status().isOk());

        verify(enrollmentService).getEnrollmentById(1L);
    }

    @Test
    void enroll_comoParticipant_conCuerpoValido_devuelve201() throws Exception {
        mockMvc.perform(post("/api/enrollments/participants/3")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"experimentId\":5,\"consentAgreed\":true}"))
                .andExpect(status().isCreated());
    }

    @Test
    void enroll_comoResearcher_devuelve403() throws Exception {
        mockMvc.perform(post("/api/enrollments/participants/3")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"experimentId\":5}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void enroll_sinExperimentId_devuelve400() throws Exception {
        mockMvc.perform(post("/api/enrollments/participants/3")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getMyEnrollments_comoParticipant_pasaElSupabaseId() throws Exception {
        mockMvc.perform(get("/api/enrollments/me").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isOk());

        verify(enrollmentService).getEnrollmentsByUserId(org.mockito.ArgumentMatchers.eq(SUPA_ID),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateEnrollmentStatus_comoResearcher_leeElStatusDelQueryParam() throws Exception {
        mockMvc.perform(put("/api/enrollments/2/status")
                        .param("status", "ACTIVE")
                        .with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isOk());

        verify(enrollmentService).updateEnrollmentStatus(2L, EnrollmentStatus.ACTIVE);
    }

    @Test
    void withdraw_comoParticipant_devuelve204() throws Exception {
        mockMvc.perform(delete("/api/enrollments/2").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isNoContent());

        verify(enrollmentService).withdrawEnrollment(2L);
    }

    @Test
    void forceDelete_comoParticipant_devuelve403() throws Exception {
        mockMvc.perform(delete("/api/enrollments/2/force").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void forceDelete_comoResearcher_devuelve204() throws Exception {
        mockMvc.perform(delete("/api/enrollments/2/force").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isNoContent());

        verify(enrollmentService).forceDeleteEnrollment(2L);
    }
}
