package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.InvitationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = InvitationController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = { SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class }))
@Import(WebMvcTestSecurityConfig.class)
class InvitationControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private InvitationService invitationService;

    private static final String SUPA_ID = "supa-123";

    @Test
    void createInvitation_comoResearcher_conEmailValido_devuelve201() throws Exception {
        mockMvc.perform(post("/api/experiments/5/invitations")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"a@test.com\"}"))
                .andExpect(status().isCreated());

        verify(invitationService).createInvitation(eq(5L), any(), eq(SUPA_ID));
    }

    @Test
    void createInvitation_emailInvalido_devuelve400() throws Exception {
        mockMvc.perform(post("/api/experiments/5/invitations")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"no-es-un-email\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createInvitation_comoParticipant_devuelve403() throws Exception {
        mockMvc.perform(post("/api/experiments/5/invitations")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"a@test.com\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getInvitation_porToken_esPublico_devuelve200() throws Exception {
        mockMvc.perform(get("/api/invitations/tok-123"))
                .andExpect(status().isOk());

        verify(invitationService).getInvitationByToken("tok-123");
    }

    @Test
    void acceptInvitation_comoParticipant_conConsentimiento_devuelve201() throws Exception {
        mockMvc.perform(post("/api/invitations/tok-123/accept")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"consentAgreed\":true}"))
                .andExpect(status().isCreated());

        verify(invitationService).acceptInvitation(eq("tok-123"), any(), eq(SUPA_ID));
    }

    @Test
    void acceptInvitation_sinConsentimiento_devuelve400() throws Exception {
        mockMvc.perform(post("/api/invitations/tok-123/accept")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"consentAgreed\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void declineInvitation_comoParticipant_devuelve204() throws Exception {
        mockMvc.perform(post("/api/invitations/tok-123/decline")
                        .with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isNoContent());

        verify(invitationService).declineInvitation("tok-123", SUPA_ID);
    }
}
