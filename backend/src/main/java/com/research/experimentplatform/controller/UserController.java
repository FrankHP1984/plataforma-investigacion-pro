package com.research.experimentplatform.controller;

import com.research.experimentplatform.dto.SyncUserRequest;
import com.research.experimentplatform.dto.UpdateUserRequest;
import com.research.experimentplatform.dto.UserAccountStatsDTO;
import com.research.experimentplatform.dto.UserDTO;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Usuarios", description = "Sincronización y gestión del perfil de usuario autenticado")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserDTO> getMe(Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(userService.getUserBySupabaseId(supabaseId));
    }

    @GetMapping("/me/stats")
    public ResponseEntity<UserAccountStatsDTO> getMyStats(Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(userService.getAccountStats(supabaseId));
    }

    @PutMapping("/me")
    public ResponseEntity<UserDTO> updateMe(
            Authentication authentication,
            @RequestBody UpdateUserRequest request) {
        String supabaseId = (String) authentication.getDetails();
        return ResponseEntity.ok(userService.updateMe(supabaseId, request));
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(Authentication authentication) {
        String supabaseId = (String) authentication.getDetails();
        userService.deleteMe(supabaseId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sync")
    public ResponseEntity<UserDTO> syncUser(
            Authentication authentication,
            @RequestBody(required = false) SyncUserRequest request) {
        String supabaseId = (String) authentication.getDetails();
        String email = (String) authentication.getPrincipal();
        UserRole role = request != null ? request.role() : null;
        String firstName = request != null ? request.firstName() : null;
        String lastName  = request != null ? request.lastName()  : null;
        UserService.SyncResult result = userService.syncUser(supabaseId, email, role, firstName, lastName);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.user());
    }
}
