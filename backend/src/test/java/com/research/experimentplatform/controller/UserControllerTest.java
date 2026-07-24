package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.UserService;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@WebMvcTest(controllers = UserController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = { SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class }))
@Import(WebMvcTestSecurityConfig.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private UserService userService;

    private static final String SUPA_ID = "supa-123";

    @Test
    void getMe_pasaElSupabaseIdDeLaAutenticacion() throws Exception {
        mockMvc.perform(get("/api/users/me").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isOk());

        verify(userService).getUserBySupabaseId(SUPA_ID);
    }

    @Test
    void updateMe_pasaElSupabaseIdYElCuerpo() throws Exception {
        mockMvc.perform(put("/api/users/me")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\"}"))
                .andExpect(status().isOk());

        verify(userService).updateMe(eq(SUPA_ID), any());
    }

    @Test
    void deleteMe_devuelve204() throws Exception {
        mockMvc.perform(delete("/api/users/me").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isNoContent());

        verify(userService).deleteMe(SUPA_ID);
    }

    @Test
    void syncUser_usuarioNuevo_devuelve201() throws Exception {
        when(userService.syncUser(eq(SUPA_ID), any(), isNull(), isNull(), isNull()))
                .thenReturn(new UserService.SyncResult(null, true));

        mockMvc.perform(post("/api/users/sync").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isCreated());
    }

    @Test
    void syncUser_usuarioExistente_devuelve200() throws Exception {
        when(userService.syncUser(eq(SUPA_ID), any(), isNull(), isNull(), isNull()))
                .thenReturn(new UserService.SyncResult(null, false));

        mockMvc.perform(post("/api/users/sync").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isOk());
    }
}
