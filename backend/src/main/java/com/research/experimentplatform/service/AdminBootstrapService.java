package com.research.experimentplatform.service;

import com.research.experimentplatform.model.AdminAction;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

// Primer ADMIN de cada entorno: las cuentas cuyo correo figura en ADMIN_EMAILS reciben el rol
// ADMIN al autenticarse. A partir de ahi, el resto de ADMIN se nombran desde el panel.
//
// Solo promociona, nunca degrada: quitar un correo de la lista no le retira el rol (eso se hace
// desde el panel, con motivo). Y exige que Supabase haya confirmado el correo; si no, bastaria
// con registrarse con el correo del creador antes que el para quedarse con la plataforma.
@Service
public class AdminBootstrapService {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapService.class);

    private final Set<String> adminEmails;
    private final UserRepository userRepository;
    private final AdminAuditService auditService;

    public AdminBootstrapService(@Value("${app.admin-emails:}") String adminEmails,
                                 UserRepository userRepository,
                                 AdminAuditService auditService) {
        this.adminEmails = Arrays.stream(adminEmails.split(","))
                .map(String::trim)
                .map(String::toLowerCase)
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    // Devuelve true si ha promocionado a la cuenta (y por tanto su rol ha cambiado).
    @Transactional
    public boolean promoteIfListed(User user, boolean emailVerified) {
        if (user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.PARTICIPANT
                || user.getEmail() == null || !adminEmails.contains(user.getEmail().toLowerCase())) {
            return false;
        }
        if (!emailVerified) {
            log.warn("{} figura en ADMIN_EMAILS pero su correo no esta confirmado: no se promociona", user.getEmail());
            return false;
        }
        UserRole anterior = user.getRole();
        user.setRole(UserRole.ADMIN);
        userRepository.save(user);
        auditService.record(user, AdminAction.ADMIN_BOOTSTRAPPED, AdminAuditService.TARGET_USER, user.getId(),
                user.getEmail(), anterior + " -> ADMIN", "Correo incluido en ADMIN_EMAILS");
        log.info("{} promocionado a ADMIN por ADMIN_EMAILS", user.getEmail());
        return true;
    }
}
