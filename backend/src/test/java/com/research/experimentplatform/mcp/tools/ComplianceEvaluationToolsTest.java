package com.research.experimentplatform.mcp.tools;

import com.research.experimentplatform.mcp.client.PlatformClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.JsonNodeFactory;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComplianceEvaluationToolsTest {
    @Mock PlatformClient client;
    @Mock ObjectMapper objectMapper;
    private ComplianceEvaluationTools tools;

    @BeforeEach void setUp() { tools = new ComplianceEvaluationTools(client, objectMapper); }

    @Test
    void createsMatrixAgainstFrozenProtocolAndDefinitionIds() {
        var response = JsonNodeFactory.instance.objectNode();
        when(client.post(eq("/api/experiments/7/compliance-evaluations"), any())).thenReturn(response);

        assertSame(response, tools.create(7L, 12L, 20L));
        @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(client).post(eq("/api/experiments/7/compliance-evaluations"), body.capture());
        assertEquals(12L, body.getValue().get("protocolVersionId"));
        assertEquals(20L, body.getValue().get("standardDefinitionId"));
    }

    @Test
    void revisionCarriesGenericEvidenceLocator() {
        var response = JsonNodeFactory.instance.objectNode();
        String path = "/api/experiments/7/compliance-evaluations/40/items/60/revisions";
        when(client.post(eq(path), any())).thenReturn(response);

        assertSame(response, tools.revise(7L, 40L, 60L, "COVERED", "MANUAL", "reviewed",
                "evidence added", null, "ProtocolVersion", "12", "section 5"));
        verify(client).post(eq(path), any());
    }
}
