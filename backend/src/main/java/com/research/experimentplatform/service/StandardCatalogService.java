package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.StandardDefinitionDTO;
import com.research.experimentplatform.dto.StandardItemDTO;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.StandardDefinition;
import com.research.experimentplatform.model.StandardDefinitionStatus;
import com.research.experimentplatform.model.StandardItem;
import com.research.experimentplatform.repository.StandardDefinitionRepository;
import com.research.experimentplatform.repository.StandardItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StandardCatalogService {
    private final StandardDefinitionRepository definitionRepository;
    private final StandardItemRepository itemRepository;

    public StandardCatalogService(StandardDefinitionRepository definitionRepository,
                                  StandardItemRepository itemRepository) {
        this.definitionRepository = definitionRepository;
        this.itemRepository = itemRepository;
    }

    @Transactional(readOnly = true)
    public List<StandardDefinitionDTO> list(boolean activeOnly) {
        List<StandardDefinition> definitions = activeOnly
                ? definitionRepository.findByStatusOrderByCodeAscVersionDesc(StandardDefinitionStatus.ACTIVE)
                : definitionRepository.findAllByOrderByCodeAscVersionDesc();
        return definitions.stream().map(this::toDefinitionDTO).toList();
    }

    @Transactional(readOnly = true)
    public StandardDefinitionDTO get(Long standardId) {
        return toDefinitionDTO(findDefinition(standardId));
    }

    @Transactional(readOnly = true)
    public List<StandardItemDTO> listItems(Long standardId) {
        findDefinition(standardId);
        return itemRepository.findByStandardDefinitionIdOrderByDisplayOrderAsc(standardId)
                .stream().map(this::toItemDTO).toList();
    }

    @Transactional(readOnly = true)
    public StandardItemDTO getItem(Long standardId, String itemCode) {
        findDefinition(standardId);
        return itemRepository.findByStandardDefinitionIdAndItemCode(standardId, itemCode)
                .map(this::toItemDTO)
                .orElseThrow(() -> new ResourceNotFoundException("Standard item not found"));
    }

    private StandardDefinition findDefinition(Long standardId) {
        return definitionRepository.findById(standardId)
                .orElseThrow(() -> new ResourceNotFoundException("Standard definition not found"));
    }

    private StandardDefinitionDTO toDefinitionDTO(StandardDefinition definition) {
        return new StandardDefinitionDTO(
                definition.getId(), definition.getCode(), definition.getName(), definition.getVersion(),
                definition.getPublicationDate(), definition.getSourceUrl(), definition.getScope(),
                definition.getStatus(), definition.getSupersedes() == null ? null : definition.getSupersedes().getId(),
                definition.getReviewedAt(), definition.getReviewedBy(),
                itemRepository.countByStandardDefinitionId(definition.getId()));
    }

    private StandardItemDTO toItemDTO(StandardItem item) {
        return new StandardItemDTO(item.getId(), item.getStandardDefinition().getId(), item.getItemCode(),
                item.getTitle(), item.getRequirementSummary(), item.getRationale(), item.getSection(),
                item.getEvidenceExpectation(), item.getDefaultSeverity(), item.getSourceUrl(),
                item.getDisplayOrder());
    }
}
