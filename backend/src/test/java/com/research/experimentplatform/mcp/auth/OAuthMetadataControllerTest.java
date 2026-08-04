package com.research.experimentplatform.mcp.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OAuthMetadataControllerTest {
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new OAuthMetadataController("https://plataforma-investigacion-pro.onrender.com")).build();
    }

    @Test
    void publishesProtectedResourceMetadataAtRootAndMcpSpecificPaths() throws Exception {
        assertProtectedResource("/.well-known/oauth-protected-resource");
        assertProtectedResource("/.well-known/oauth-protected-resource/mcp");
    }

    private void assertProtectedResource(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resource").value("https://plataforma-investigacion-pro.onrender.com/mcp"))
                .andExpect(jsonPath("$.authorization_servers[0]")
                        .value("https://plataforma-investigacion-pro.onrender.com"));
    }
}
