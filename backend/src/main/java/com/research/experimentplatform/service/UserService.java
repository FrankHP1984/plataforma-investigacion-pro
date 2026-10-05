package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.UpdateUserRequest;
import com.research.experimentplatform.dto.UserAccountStatsDTO;
import com.research.experimentplatform.dto.UserDTO;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.Enrollment;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.EnrollmentRepository;
import com.research.experimentplatform.repository.ExperimentRepository;
import com.research.experimentplatform.repository.ParticipantRepository;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final ExperimentRepository experimentRepository;
    private final ParticipantRepository participantRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ResponseRepository responseRepository;

    public UserService(UserRepository userRepository,
                       ExperimentRepository experimentRepository,
                       ParticipantRepository participantRepository,
                       EnrollmentRepository enrollmentRepository,
                       ResponseRepository responseRepository) {
        this.userRepository = userRepository;
        this.experimentRepository = experimentRepository;
        this.participantRepository = participantRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.responseRepository = responseRepository;
    }

    public UserDTO getUserBySupabaseId(String supabaseId) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new com.research.experimentplatform.exception.ResourceNotFoundException("User not found"));
        return convertToDTO(user);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    public record SyncResult(UserDTO user, boolean created) {}

    // El frontend llama a /users/sync con un rol fijo ('RESEARCHER' al registrarse o al volver de
    // AuthCallback), asi que sincronizar NO puede reescribir a ciegas el rol de una cuenta que ya
    // existe: una cuenta TESTER se degradaba sola a RESEARCHER con solo iniciar sesion, dejando el
    // Banco de Pruebas inservible hasta arreglar el rol a mano en base de datos.
    //
    // ADMIN y TESTER son roles concedidos (a mano o desde el panel de administracion), nunca
    // elegidos por el cliente: sincronizar no puede asignarlos ni quitarlos. Sin esto cualquier
    // cuenta podia hacerse ADMIN enviando {"role":"ADMIN"}, y un ADMIN que aceptaba una
    // invitacion de participante quedaba degradado a PARTICIPANT.
    private static boolean puedeReemplazarRol(User existing, UserRole entrante) {
        return entrante != null && !esRolConcedido(existing.getRole());
    }

    private static boolean esRolConcedido(UserRole role) {
        return role == UserRole.ADMIN || role == UserRole.TESTER;
    }

    @Transactional
    public SyncResult syncUser(String supabaseId, String email, UserRole role, String firstName, String lastName) {
        if (esRolConcedido(role)) {
            throw new BadRequestException("Ese rol no se puede solicitar");
        }
        Optional<User> bySupabaseId = userRepository.findBySupabaseId(supabaseId);
        if (bySupabaseId.isPresent()) {
            User existing = bySupabaseId.get();
            existing.setEmail(email);
            if (puedeReemplazarRol(existing, role)) existing.setRole(role);
            if (firstName != null && !firstName.isBlank() && (existing.getFirstName() == null || existing.getFirstName().isBlank())) existing.setFirstName(firstName);
            if (lastName  != null && !lastName.isBlank()  && (existing.getLastName()  == null || existing.getLastName().isBlank()))  existing.setLastName(lastName);
            return new SyncResult(convertToDTO(userRepository.save(existing)), false);
        }

        // El mismo email puede existir ya (registro previo parcial): enlazar el supabaseId en vez de duplicar
        Optional<User> byEmail = userRepository.findByEmail(email);
        if (byEmail.isPresent()) {
            User existing = byEmail.get();
            existing.setSupabaseId(supabaseId);
            if (puedeReemplazarRol(existing, role)) existing.setRole(role);
            if (firstName != null && !firstName.isBlank() && (existing.getFirstName() == null || existing.getFirstName().isBlank())) existing.setFirstName(firstName);
            if (lastName  != null && !lastName.isBlank()  && (existing.getLastName()  == null || existing.getLastName().isBlank()))  existing.setLastName(lastName);
            return new SyncResult(convertToDTO(userRepository.save(existing)), false);
        }

        User newUser = new User(supabaseId, email, role != null ? role : UserRole.PARTICIPANT);
        newUser.setFirstName(firstName);
        newUser.setLastName(lastName);
        return new SyncResult(convertToDTO(userRepository.save(newUser)), true);
    }

    public Page<UserDTO> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(this::convertToDTO);
    }

    @Transactional
    public UserDTO updateUserRole(Long id, UserRole newRole) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setRole(newRole);
        return convertToDTO(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("User not found");
        }
        userRepository.deleteById(id);
    }

    @Transactional
    public void deleteMe(String supabaseId) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getRole() == UserRole.RESEARCHER) {
            // Delete all experiments (cascades to phases, groups, invitations, enrollments, responses)
            experimentRepository.deleteAll(experimentRepository.findByOwnerId(user.getId()));
        } else if (user.getRole() == UserRole.PARTICIPANT) {
            participantRepository.findByUserId(user.getId()).ifPresent(participant -> {
                // Delete enrollments (cascades to responses)
                List<Enrollment> enrollments = enrollmentRepository.findByParticipantId(participant.getId());
                enrollmentRepository.deleteAll(enrollments);
                participantRepository.delete(participant);
            });
        }

        userRepository.delete(user);
    }

    @Transactional
    public UserDTO updateMe(String supabaseId, UpdateUserRequest req) {
        User user = userRepository.findBySupabaseId(supabaseId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (req.firstName() != null) { user.setFirstName(req.firstName()); }
        if (req.name() != null && req.firstName() == null) { user.setFirstName(req.name()); }
        if (req.lastName() != null) { user.setLastName(req.lastName()); }
        if (req.institution() != null) { user.setInstitution(req.institution()); }
        if (req.department() != null) { user.setDepartment(req.department()); }
        if (req.position() != null) { user.setPosition(req.position()); }
        if (req.roleTitle() != null && req.position() == null) { user.setPosition(req.roleTitle()); }
        if (req.bio() != null) { user.setBio(req.bio()); }
        if (req.orcidId() != null) { user.setOrcidId(req.orcidId()); }
        if (req.language() != null) { user.setLanguage(req.language()); }
        if (req.timezone() != null) { user.setTimezone(req.timezone()); }
        if (req.researchArea() != null) { user.setResearchArea(req.researchArea()); }
        if (req.preferredDesign() != null) { user.setPreferredDesign(req.preferredDesign()); }

        return convertToDTO(userRepository.save(user));
    }

    public UserDTO convertToDTO(User user) {
        return new UserDTO(
            user.getId(),
            user.getEmail(),
            user.getRole(),
            user.getFirstName(),
            user.getLastName(),
            user.getInstitution(),
            user.getDepartment(),
            user.getPosition(),
            user.getBio(),
            user.getOrcidId(),
            user.getLanguage(),
            user.getTimezone(),
            user.getResearchArea(),
            user.getPreferredDesign(),
            user.getCreatedAt()
        );
    }

    // Estadisticas reales de la cuenta para el panel "Mi perfil": experimentos, participantes y
    // respuestas de los experimentos a los que el investigador tiene acceso (como PI o como
    // colaborador activo — misma regla que findAccessibleBy).
    public UserAccountStatsDTO getAccountStats(String supabaseId) {
        List<Long> experimentIds = experimentRepository.findAccessibleIdsBy(supabaseId);
        if (experimentIds.isEmpty()) {
            return new UserAccountStatsDTO(0, 0, 0);
        }
        long participantsTotal = enrollmentRepository.countDistinctParticipantsByExperimentIdIn(experimentIds);
        long responsesTotal = responseRepository.countByExperimentIdIn(experimentIds);
        return new UserAccountStatsDTO(experimentIds.size(), participantsTotal, responsesTotal);
    }
}
