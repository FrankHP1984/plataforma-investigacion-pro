package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.StandardDefinitionDTO;
import com.research.experimentplatform.dto.StandardItemDTO;
import com.research.experimentplatform.service.StandardCatalogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/standards")
@PreAuthorize("hasAnyRole('RESEARCHER', 'TESTER', 'ADMIN')")
@Tag(name = "Catálogo metodológico",
        description = "Versiones revisadas de estándares de transparencia y sus ítems; consulta solamente")
public class StandardCatalogController {
    private final StandardCatalogService catalogService;

    public StandardCatalogController(StandardCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public ResponseEntity<List<StandardDefinitionDTO>> list(
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return ResponseEntity.ok(catalogService.list(activeOnly));
    }

    @GetMapping("/{standardId}")
    public ResponseEntity<StandardDefinitionDTO> get(@PathVariable Long standardId) {
        return ResponseEntity.ok(catalogService.get(standardId));
    }

    @GetMapping("/{standardId}/items")
    public ResponseEntity<List<StandardItemDTO>> listItems(@PathVariable Long standardId) {
        return ResponseEntity.ok(catalogService.listItems(standardId));
    }

    @GetMapping("/{standardId}/items/{itemCode}")
    public ResponseEntity<StandardItemDTO> getItem(@PathVariable Long standardId,
                                                    @PathVariable String itemCode) {
        return ResponseEntity.ok(catalogService.getItem(standardId, itemCode));
    }
}
