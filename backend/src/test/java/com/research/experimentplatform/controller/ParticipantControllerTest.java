package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.ParticipantService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ParticipantController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = { SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class }))
@Import(WebMvcTestSecurityConfig.class)
class ParticipantControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ParticipantService participantService;

    private static final String SUPA_ID = "supa-part";

    @Test
    void createParticipant_comoParticipant_devuelve201YPasaSupabaseId() throws Exception {
        mockMvc.perform(post("/api/participants").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isCreated());

        verify(participantService).createParticipant(SUPA_ID);
    }

    @Test
    void createParticipant_comoResearcher_devuelve403() throws Exception {
        mockMvc.perform(post("/api/participants").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getMyProfile_comoParticipant_devuelve200() throws Exception {
        mockMvc.perform(get("/api/participants/me").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isOk());

        verify(participantService).getParticipantByUserId(SUPA_ID);
    }

    @Test
    void getParticipant_comoResearcher_devuelve200YPasaSupabaseIdSinAdmin() throws Exception {
        mockMvc.perform(get("/api/participants/7").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isOk());

        verify(participantService).getParticipant(7L, SUPA_ID, false);
    }

    @Test
    void getParticipant_comoAdmin_devuelve200YPasaFlagAdmin() throws Exception {
        mockMvc.perform(get("/api/participants/7").with(TestAuth.admin(SUPA_ID)))
                .andExpect(status().isOk());

        verify(participantService).getParticipant(7L, SUPA_ID, true);
    }

    @Test
    void getParticipant_comoParticipant_devuelve403() throws Exception {
        mockMvc.perform(get("/api/participants/7").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateParticipant_comoParticipant_pasaIdYSupabaseId() throws Exception {
        mockMvc.perform(put("/api/participants/7")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"bio\":\"Hola\"}"))
                .andExpect(status().isOk());

        verify(participantService).updateParticipant(eq(7L), any(), eq(SUPA_ID));
    }

    @Test
    void updateParticipant_bioDemasiadoLarga_devuelve400() throws Exception {
        String bio = "x".repeat(501);
        mockMvc.perform(put("/api/participants/7")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"bio\":\"" + bio + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
