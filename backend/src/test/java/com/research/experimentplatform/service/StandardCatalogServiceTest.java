package com.research.experimentplatform.service;

import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.StandardDefinitionRepository;
import com.research.experimentplatform.repository.StandardItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StandardCatalogServiceTest {
    @Mock StandardDefinitionRepository definitionRepository;
    @Mock StandardItemRepository itemRepository;

    private StandardCatalogService service;
    private StandardDefinition spirit;

    @BeforeEach
    void setUp() {
        service = new StandardCatalogService(definitionRepository, itemRepository);
        spirit = new StandardDefinition();
        spirit.setId(1L);
        spirit.setCode("SPIRIT_2025");
        spirit.setName("SPIRIT");
        spirit.setVersion("2025");
        spirit.setPublicationDate(LocalDate.of(2025, 4, 28));
        spirit.setSourceUrl("https://doi.org/10.1136/bmj-2024-081477");
        spirit.setScope("Protocolos de ensayos aleatorizados");
        spirit.setStatus(StandardDefinitionStatus.ACTIVE);
        spirit.setReviewedAt(Instant.parse("2026-08-03T22:00:00Z"));
        spirit.setReviewedBy("methodology-review");
    }

    @Test
    void listDefaultsCanBeRestrictedToActiveDefinitions() {
        when(definitionRepository.findByStatusOrderByCodeAscVersionDesc(StandardDefinitionStatus.ACTIVE))
                .thenReturn(List.of(spirit));
        when(itemRepository.countByStandardDefinitionId(1L)).thenReturn(34L);

        var result = service.list(true);

        assertEquals(1, result.size());
        assertEquals("SPIRIT_2025", result.getFirst().code());
        assertEquals(34, result.getFirst().itemCount());
        verify(definitionRepository, never()).findAllByOrderByCodeAscVersionDesc();
    }

    @Test
    void listCanIncludeHistoricalAndDraftDefinitions() {
        when(definitionRepository.findAllByOrderByCodeAscVersionDesc()).thenReturn(List.of(spirit));

        assertEquals(1, service.list(false).size());

        verify(definitionRepository, never())
                .findByStatusOrderByCodeAscVersionDesc(any());
    }

    @Test
    void itemsKeepCatalogOrderAndExposeDefinitionId() {
        StandardItem item = item("21", 21);
        when(definitionRepository.findById(1L)).thenReturn(Optional.of(spirit));
        when(itemRepository.findByStandardDefinitionIdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(item));

        var result = service.listItems(1L);

        assertEquals("21", result.getFirst().itemCode());
        assertEquals(1L, result.getFirst().standardDefinitionId());
        assertEquals(StandardItemSeverity.CRITICAL, result.getFirst().defaultSeverity());
    }

    @Test
    void getItemUsesDefinitionAndStableItemCode() {
        StandardItem item = item("21", 21);
        when(definitionRepository.findById(1L)).thenReturn(Optional.of(spirit));
        when(itemRepository.findByStandardDefinitionIdAndItemCode(1L, "21"))
                .thenReturn(Optional.of(item));

        assertEquals("Aleatorización", service.getItem(1L, "21").title());
    }

    @Test
    void missingDefinitionIsExplicit() {
        when(definitionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.listItems(99L));
        verifyNoInteractions(itemRepository);
    }

    @Test
    void missingItemIsExplicit() {
        when(definitionRepository.findById(1L)).thenReturn(Optional.of(spirit));
        when(itemRepository.findByStandardDefinitionIdAndItemCode(1L, "999"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getItem(1L, "999"));
    }

    private StandardItem item(String code, int order) {
        StandardItem item = new StandardItem();
        item.setId(10L);
        item.setStandardDefinition(spirit);
        item.setItemCode(code);
        item.setTitle("Aleatorización");
        item.setRequirementSummary("Resumen propio");
        item.setRationale("Razón");
        item.setSection("Métodos");
        item.setEvidenceExpectation("Especificación congelada");
        item.setDefaultSeverity(StandardItemSeverity.CRITICAL);
        item.setSourceUrl(spirit.getSourceUrl());
        item.setDisplayOrder(order);
        return item;
    }
}
