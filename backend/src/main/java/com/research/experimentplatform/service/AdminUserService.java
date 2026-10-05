package com.research.experimentplatform.service;

import com.research.experimentplatform.config.AppEnvironment;
import com.research.experimentplatform.dto.AdminUserDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.UserRepository;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

// Gestion de cuentas desde el panel de administracion: buscar, cambiar el rol y suspender.
//
// Salvaguardas deliberadas:
//   - Nadie puede aplicarse una accion a si mismo (evita quedarse fuera por error).
//   - No se puede dejar la plataforma sin ningun ADMIN.
//   - Las cuentas de participante no cambian de rol desde aqui: tienen otro tipo de datos
//     asociados (Participant, inscripciones) y convertirlas en investigador no tiene sentido.
//   - Para suspender a un ADMIN hay que quitarle antes el rol, en dos pasos y con dos motivos.
//   - TESTER solo se asigna fuera de produccion: el Banco de Pruebas vive en staging.
// Cada accion exige motivo y queda en el registro de administracion.
@Service
public class AdminUserService {

    private static final Set<UserRole> ROLES_ASIGNABLES = Set.of(UserRole.RESEARCHER, UserRole.TESTER, UserRole.ADMIN);

    private final UserRepository userRepository;
    private final ExperimentRepository experimentRepository;
    private final AdminAuditService auditService;
    private final AppEnvironment appEnvironment;

    public AdminUserService(UserRepository userRepository, ExperimentRepository experimentRepository,
                            AdminAuditService auditService, AppEnvironment appEnvironment) {
        this.userRepository = userRepository;
        this.experimentRepository = experimentRepository;
        this.auditService = auditService;
        this.appEnvironment = appEnvironment;
    }

    public Page<AdminUserDTO> search(String query, UserRole role, Pageable pageable) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return userRepository.searchForAdmin(q, role, pageable).map(this::toDTO);
    }

    @Transactional
    public AdminUserDTO changeRole(Long userId, UserRole newRole, String reason, String adminSupabaseId) {
        User admin = findBySupabaseId(adminSupabaseId);
        User target = findById(userId);
        requireReason(reason);
        if (target.getId().equals(admin.getId())) {
            throw new BadRequestException(ValidationMessages.ADMIN_NO_A_TI_MISMO);
        }
        if (target.getRole() == UserRole.PARTICIPANT) {
            throw new BadRequestException(ValidationMessages.ADMIN_PARTICIPANTE_NO_CAMBIA_ROL);
        }
        if (!ROLES_ASIGNABLES.contains(newRole)) {
            throw new BadRequestException(ValidationMessages.ADMIN_ROL_NO_ASIGNABLE);
        }
        if (newRole == UserRole.TESTER && !appEnvironment.isTestBenchEnabled()) {
            throw new BadRequestException(ValidationMessages.ADMIN_TESTER_SOLO_STAGING);
        }
        if (target.getRole() == newRole) {
            throw new BadRequestException(ValidationMessages.ADMIN_ROL_SIN_CAMBIO);
        }
        if (target.getRole() == UserRole.ADMIN && userRepository.countByRole(UserRole.ADMIN) <= 1) {
            throw new BadRequestException(ValidationMessages.ADMIN_ULTIMO_ADMIN);
        }

        UserRole anterior = target.getRole();
        target.setRole(newRole);
        User guardado = userRepository.save(target);
        auditService.record(admin, AdminAction.ROLE_CHANGED, AdminAuditService.TARGET_USER, target.getId(),
                target.getEmail(), anterior + " -> " + newRole, reason.trim());
        return toDTO(guardado);
    }

    @Transactional
    public AdminUserDTO suspend(Long userId, String reason, String adminSupabaseId) {
        User admin = findBySupabaseId(adminSupabaseId);
        User target = findById(userId);
        requireReason(reason);
        if (target.getId().equals(admin.getId())) {
            throw new BadRequestException(ValidationMessages.ADMIN_NO_A_TI_MISMO);
        }
        if (target.getRole() == UserRole.ADMIN) {
            throw new BadRequestException(ValidationMessages.ADMIN_SUSPENDER_ADMIN);
        }
        if (target.isSuspended()) {
            throw new BadRequestException(ValidationMessages.ADMIN_YA_SUSPENDIDA);
        }

        target.setSuspendedAt(LocalDateTime.now());
        target.setSuspendedReason(truncate(reason.trim(), 500));
        target.setSuspendedBy(admin);
        User guardado = userRepository.save(target);
        auditService.record(admin, AdminAction.USER_SUSPENDED, AdminAuditService.TARGET_USER, target.getId(),
                target.getEmail(), null, reason.trim());
        return toDTO(guardado);
    }

    @Transactional
    public AdminUserDTO reactivate(Long userId, String reason, String adminSupabaseId) {
        User admin = findBySupabaseId(adminSupabaseId);
        User target = findById(userId);
        requireReason(reason);
        if (!target.isSuspended()) {
            throw new BadRequestException(ValidationMessages.ADMIN_NO_SUSPENDIDA);
        }

        target.setSuspendedAt(null);
        target.setSuspendedReason(null);
        target.setSuspendedBy(null);
        User guardado = userRepository.save(target);
        auditService.record(admin, AdminAction.USER_REACTIVATED, AdminAuditService.TARGET_USER, target.getId(),
                target.getEmail(), null, reason.trim());
        return toDTO(guardado);
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException(ValidationMessages.ADMIN_MOTIVO_OBLIGATORIO);
        }
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ADMIN_USUARIO_NO_ENCONTRADO));
    }

    private User findBySupabaseId(String supabaseId) {
        return userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException(ValidationMessages.ADMIN_USUARIO_NO_ENCONTRADO));
    }

    private AdminUserDTO toDTO(User u) {
        return new AdminUserDTO(
                u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getRole(), u.getInstitution(),
                u.getCreatedAt(), u.isSynthetic(), u.getSuspendedAt(), u.getSuspendedReason(),
                experimentRepository.countByOwnerId(u.getId()));
    }
}
