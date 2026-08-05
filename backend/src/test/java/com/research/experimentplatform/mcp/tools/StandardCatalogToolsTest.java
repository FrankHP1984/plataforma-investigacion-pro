package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.JsonNodeFactory;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StandardCatalogToolsTest {
    @Mock PlatformClient platformClient;
    @Mock ObjectMapper objectMapper;

    private StandardCatalogTools tools;

    @BeforeEach
    void setUp() {
        tools = new StandardCatalogTools(platformClient, objectMapper);
    }

    @Test
    void listDefaultsToActiveDefinitions() {
        var response = JsonNodeFactory.instance.arrayNode();
        when(platformClient.get("/api/standards?activeOnly=true")).thenReturn(response);

        assertSame(response, tools.listar(null));
    }

    @Test
    void listCanIncludeInactiveDefinitions() {
        var response = JsonNodeFactory.instance.arrayNode();
        when(platformClient.get("/api/standards?activeOnly=false")).thenReturn(response);

        assertSame(response, tools.listar(true));
    }

    @Test
    void itemLookupUsesStableCode() {
        var response = JsonNodeFactory.instance.objectNode();
        when(platformClient.get("/api/standards/1/items/24a")).thenReturn(response);

        assertSame(response, tools.consultarItem(1L, "24a"));
        verify(platformClient).get("/api/standards/1/items/24a");
    }
}
