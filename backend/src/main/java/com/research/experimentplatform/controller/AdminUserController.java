package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.AdminReasonRequest;
import com.research.experimentplatform.dto.AdminUserDTO;
import com.research.experimentplatform.dto.ChangeRoleRequest;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.service.AdminUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@Tag(name = "Administración: usuarios", description = "Buscar cuentas, cambiar su rol y suspenderlas")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    private static String supabaseId(Authentication authentication) {
        return (String) authentication.getDetails();
    }

    @GetMapping
    public ResponseEntity<Page<AdminUserDTO>> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) UserRole role,
            @PageableDefault(size = 25, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminUserService.search(query, role, pageable));
    }

    @PatchMapping("/{userId}/role")
    public ResponseEntity<AdminUserDTO> changeRole(@PathVariable Long userId,
                                                   @Valid @RequestBody ChangeRoleRequest request,
                                                   Authentication authentication) {
        return ResponseEntity.ok(adminUserService.changeRole(
                userId, request.role(), request.reason(), supabaseId(authentication)));
    }

    @PostMapping("/{userId}/suspend")
    public ResponseEntity<AdminUserDTO> suspend(@PathVariable Long userId,
                                                @Valid @RequestBody AdminReasonRequest request,
                                                Authentication authentication) {
        return ResponseEntity.ok(adminUserService.suspend(userId, request.reason(), supabaseId(authentication)));
    }

    @PostMapping("/{userId}/reactivate")
    public ResponseEntity<AdminUserDTO> reactivate(@PathVariable Long userId,
                                                   @Valid @RequestBody AdminReasonRequest request,
                                                   Authentication authentication) {
        return ResponseEntity.ok(adminUserService.reactivate(userId, request.reason(), supabaseId(authentication)));
    }
}
