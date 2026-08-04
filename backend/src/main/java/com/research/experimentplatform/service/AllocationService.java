package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.*;
import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.exception.ForbiddenException;
import com.research.experimentplatform.exception.ResourceNotFoundException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AllocationService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String SYSTEM_ACTOR = "system:allocation-engine";

    private final ExperimentRepository experimentRepository;
    private final GroupRepository groupRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AllocationSpecificationRepository specificationRepository;
    private final AllocationArmRepository armRepository;
    private final AllocationSlotRepository slotRepository;
    private final AllocationAuditEventRepository auditRepository;
    private final AllocationSequenceGenerator sequenceGenerator;
    private final OwnershipChecker ownershipChecker;

    public AllocationService(ExperimentRepository experimentRepository, GroupRepository groupRepository,
                             EnrollmentRepository enrollmentRepository,
                             AllocationSpecificationRepository specificationRepository,
                             AllocationArmRepository armRepository, AllocationSlotRepository slotRepository,
                             AllocationAuditEventRepository auditRepository,
                             AllocationSequenceGenerator sequenceGenerator, OwnershipChecker ownershipChecker) {
        this.experimentRepository = experimentRepository;
        this.groupRepository = groupRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.specificationRepository = specificationRepository;
        this.armRepository = armRepository;
        this.slotRepository = slotRepository;
        this.auditRepository = auditRepository;
        this.sequenceGenerator = sequenceGenerator;
        this.ownershipChecker = ownershipChecker;
    }

    @Transactional
    public AllocationPlanDTO configure(Long experimentId, ConfigureAllocationRequest request, String actor) {
        Experiment experiment = getExperiment(experimentId);
        requireModifiableDraftBetweenSubjects(experiment, actor);
        if (specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(
                experimentId, AllocationPlanStatus.LOCKED).isPresent()) {
            throw new ConflictException("The allocation plan is already locked");
        }

        List<Group> groups = groupRepository.findByExperimentId(experimentId).stream()
                .sorted(Comparator.comparing(Group::getId)).toList();
        validateWeights(groups, request.allocationWeights());

        specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(
                experimentId, AllocationPlanStatus.DRAFT).ifPresent(previous -> {
                    previous.setStatus(AllocationPlanStatus.SUPERSEDED);
                    specificationRepository.save(previous);
                });
        int version = specificationRepository.findFirstByExperimentIdOrderByVersionDesc(experimentId)
                .map(existing -> existing.getVersion() + 1).orElse(1);

        AllocationSpecification specification = new AllocationSpecification();
        specification.setExperiment(experiment);
        specification.setVersion(version);
        specification.setAlgorithm(request.algorithm());
        specification.setStatus(AllocationPlanStatus.DRAFT);
        specification.setPlannedSampleSize(request.plannedSampleSize());
        specification.setAlgorithmVersion(sequenceGenerator.versionFor(request.algorithm()));
        specification.getBlockSizes().addAll(request.blockSizes() == null ? List.of() : request.blockSizes());
        specification.setCreatedBy(actor);
        specification = specificationRepository.saveAndFlush(specification);

        for (int i = 0; i < groups.size(); i++) {
            AllocationArm arm = new AllocationArm();
            arm.setSpecification(specification);
            arm.setGroup(groups.get(i));
            arm.setWeight(request.allocationWeights().get(groups.get(i).getId()));
            arm.setArmOrder(i + 1);
            specification.getArms().add(arm);
        }
        try {
            sequenceGenerator.validateConfiguration(specification.getAlgorithm(), specification.getArms(),
                    specification.getPlannedSampleSize(), specification.getBlockSizes());
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(exception.getMessage());
        }
        armRepository.saveAll(specification.getArms());
        audit(specification, null, AllocationEventType.PLAN_CONFIGURED, actor,
                "version=" + version + ";algorithm=" + request.algorithm()
                        + ";plannedSampleSize=" + request.plannedSampleSize()
                        + ";blockSizes=" + specification.getBlockSizes());
        return toDTO(specification);
    }

    @Transactional(readOnly = true)
    public AllocationPlanDTO getCurrent(Long experimentId, String actor) {
        Experiment experiment = getExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, actor)) {
            throw new ForbiddenException("You do not have permission to view this allocation plan");
        }
        AllocationSpecification specification = specificationRepository
                .findFirstByExperimentIdOrderByVersionDesc(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation plan not found; this experiment uses legacy allocation"));
        return toDTO(specification);
    }

    @Transactional
    public AllocationPlanDTO lock(Long experimentId, String actor) {
        Experiment experiment = getExperiment(experimentId);
        ownershipChecker.checkPrincipalInvestigator(experiment, actor);
        if (experiment.getDesignType() != DesignType.BETWEEN_SUBJECTS) {
            throw new BadRequestException("Allocation plans currently apply only to BETWEEN_SUBJECTS");
        }
        if (experiment.getStatus() != ExperimentStatus.DRAFT) {
            throw new ConflictException("The allocation plan must be locked before experiment activation");
        }
        AllocationSpecification current = specificationRepository
                .findFirstByExperimentIdOrderByVersionDesc(experimentId)
                .orElseThrow(() -> new BadRequestException("Configure the allocation plan before locking it"));
        AllocationSpecification specification = specificationRepository.findByIdForUpdate(current.getId()).orElseThrow();
        if (specification.getStatus() == AllocationPlanStatus.LOCKED) return toDTO(specification);
        if (specification.getStatus() != AllocationPlanStatus.DRAFT) {
            throw new ConflictException("Only the current draft allocation plan can be locked");
        }
        if (enrollmentRepository.findByExperimentId(experimentId).stream().anyMatch(e -> e.getGroup() != null)) {
            throw new ConflictException("Cannot lock a randomized plan after participants have been preassigned to groups");
        }

        List<AllocationArm> arms = armRepository.findBySpecificationIdOrderByArmOrderAsc(specification.getId());
        Set<Long> currentGroupIds = groupRepository.findByExperimentId(experimentId).stream()
                .map(Group::getId).collect(Collectors.toSet());
        Set<Long> plannedGroupIds = arms.stream().map(arm -> arm.getGroup().getId()).collect(Collectors.toSet());
        if (arms.size() < 2 || !currentGroupIds.equals(plannedGroupIds)) {
            throw new ConflictException("Experiment groups changed after the plan was configured; create a new allocation version");
        }
        byte[] entropy = new byte[32];
        SECURE_RANDOM.nextBytes(entropy);
        List<AllocationSequenceGenerator.GeneratedEntry> sequence = sequenceGenerator.generatePlan(
                specification.getAlgorithm(), arms,
                specification.getPlannedSampleSize(), specification.getBlockSizes(), entropy);
        List<AllocationSlot> slots = new ArrayList<>(sequence.size());
        for (int i = 0; i < sequence.size(); i++) {
            AllocationSlot slot = new AllocationSlot();
            slot.setSpecification(specification);
            AllocationSequenceGenerator.GeneratedEntry generated = sequence.get(i);
            slot.setGroup(generated.group());
            slot.setSlotOrder(i + 1);
            slot.setBlockNumber(generated.blockNumber());
            slot.setBlockSize(generated.blockSize());
            slot.setPositionInBlock(generated.positionInBlock());
            slot.setStatus(AllocationSlotStatus.AVAILABLE);
            slots.add(slot);
        }
        slotRepository.saveAll(slots);
        specification.setEntropyCommitment(sha256Hex(entropy));
        specification.setSequenceDigest(sequenceDigest(sequence));
        specification.setStatus(AllocationPlanStatus.LOCKED);
        specification.setLockedAt(LocalDateTime.now());
        specificationRepository.save(specification);
        audit(specification, null, AllocationEventType.PLAN_LOCKED, actor,
                "version=" + specification.getVersion() + ";slots=" + slots.size()
                        + ";algorithmVersion=" + specification.getAlgorithmVersion());
        Arrays.fill(entropy, (byte) 0);
        return toDTO(specification);
    }

    @Transactional(readOnly = true)
    public AllocationSimulationDTO simulate(Long experimentId, String actor) {
        Experiment experiment = getExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, actor)) {
            throw new ForbiddenException("You do not have permission to simulate this allocation plan");
        }
        AllocationSpecification specification = specificationRepository
                .findFirstByExperimentIdAndStatusOrderByVersionDesc(experimentId, AllocationPlanStatus.DRAFT)
                .orElseThrow(() -> new BadRequestException("Only a draft allocation plan can be simulated"));
        List<AllocationArm> arms = armRepository.findBySpecificationIdOrderByArmOrderAsc(specification.getId());
        byte[] simulationEntropy = new byte[32];
        SECURE_RANDOM.nextBytes(simulationEntropy);
        List<Group> sequence = sequenceGenerator.generate(specification.getAlgorithm(), arms,
                specification.getPlannedSampleSize(), specification.getBlockSizes(), simulationEntropy);
        Arrays.fill(simulationEntropy, (byte) 0);
        LinkedHashMap<Long, Integer> counts = new LinkedHashMap<>();
        arms.forEach(arm -> counts.put(arm.getGroup().getId(), 0));
        int assigned = 0;
        int totalWeight = arms.stream().mapToInt(AllocationArm::getWeight).sum();
        int maximumDeviation = 0;
        for (Group group : sequence) {
            assigned++;
            counts.compute(group.getId(), (ignored, count) -> count + 1);
            for (AllocationArm arm : arms) {
                double expected = assigned * (arm.getWeight() / (double) totalWeight);
                int actual = counts.get(arm.getGroup().getId());
                maximumDeviation = Math.max(maximumDeviation,
                        (int) Math.ceil(Math.abs(actual - expected)));
            }
        }
        String simulationNote = specification.getAlgorithm() == AllocationAlgorithm.PERMUTED_BLOCKS
                ? "Independent complete-block simulation; real block sizes, boundaries and production sequence remain hidden."
                : "Independent illustrative simulation; it is not the hidden production sequence.";
        return new AllocationSimulationDTO(sequence.size(), counts, maximumDeviation, simulationNote);
    }

    @Transactional(readOnly = true)
    public List<AllocationAuditEventDTO> auditTrail(Long experimentId, String actor) {
        Experiment experiment = getExperiment(experimentId);
        if (!ownershipChecker.canView(experiment, actor)) {
            throw new ForbiddenException("You do not have permission to view the allocation audit trail");
        }
        AllocationSpecification specification = specificationRepository
                .findFirstByExperimentIdOrderByVersionDesc(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation plan not found"));
        return auditRepository.findBySpecificationIdOrderByOccurredAtAscIdAsc(specification.getId()).stream()
                .map(event -> new AllocationAuditEventDTO(event.getId(), event.getEventType(),
                        event.getEnrollment() != null ? event.getEnrollment().getId() : null,
                        event.getActor(), event.getDetails(), event.getOccurredAt()))
                .toList();
    }

    /** Returns empty for legacy experiments, preserving their existing behavior. */
    @Transactional
    public Optional<AllocationSlot> reserveNextSlot(Experiment experiment) {
        Optional<AllocationSpecification> locked = specificationRepository
                .findFirstByExperimentIdAndStatusOrderByVersionDesc(experiment.getId(), AllocationPlanStatus.LOCKED);
        if (locked.isEmpty()) return Optional.empty();
        AllocationSpecification specification = specificationRepository.findByIdForUpdate(locked.get().getId()).orElseThrow();
        return Optional.of(slotRepository.findNextAvailableForUpdate(specification.getId())
                .orElseThrow(() -> new ConflictException("The randomized allocation sequence is exhausted")));
    }

    @Transactional(readOnly = true)
    public boolean usesLockedPlan(Experiment experiment) {
        return experiment.getDesignType() == DesignType.BETWEEN_SUBJECTS
                && specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(
                experiment.getId(), AllocationPlanStatus.LOCKED).isPresent();
    }

    @Transactional
    public void consume(AllocationSlot slot, Enrollment enrollment) {
        if (slot.getStatus() != AllocationSlotStatus.AVAILABLE || slot.getEnrollment() != null) {
            throw new ConflictException("The allocation slot has already been consumed");
        }
        slot.setStatus(AllocationSlotStatus.CONSUMED);
        slot.setEnrollment(enrollment);
        slot.setConsumedAt(LocalDateTime.now());
        slotRepository.save(slot);
        audit(slot.getSpecification(), enrollment, AllocationEventType.PARTICIPANT_RANDOMIZED,
                "participant:" + enrollment.getParticipant().getId(),
                "slot=" + slot.getSlotOrder() + ";groupId=" + slot.getGroup().getId()
                        + ";algorithmVersion=" + slot.getSpecification().getAlgorithmVersion());
    }

    public void validateActivation(Experiment experiment) {
        if (experiment.getDesignType() != DesignType.BETWEEN_SUBJECTS) return;
        specificationRepository.findFirstByExperimentIdOrderByVersionDesc(experiment.getId()).ifPresent(specification -> {
            if (specification.getStatus() != AllocationPlanStatus.LOCKED) {
                throw new BadRequestException("Lock the allocation plan before activating the experiment");
            }
        });
    }

    public void validateExplicitAssignment(Experiment experiment) {
        if (experiment.getDesignType() == DesignType.BETWEEN_SUBJECTS
                && specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(
                experiment.getId(), AllocationPlanStatus.LOCKED).isPresent()) {
            throw new ConflictException("Groups are assigned by the locked randomization plan");
        }
    }

    public void validateStructureChange(Experiment experiment) {
        if (experiment.getDesignType() == DesignType.BETWEEN_SUBJECTS
                && specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(
                experiment.getId(), AllocationPlanStatus.LOCKED).isPresent()) {
            throw new ConflictException("Groups and design type are immutable after the allocation plan is locked");
        }
    }

    private Experiment getExperiment(Long experimentId) {
        return experimentRepository.findById(experimentId)
                .orElseThrow(() -> new ResourceNotFoundException("Experiment not found"));
    }

    private void requireModifiableDraftBetweenSubjects(Experiment experiment, String actor) {
        if (!ownershipChecker.canModify(experiment, actor)) {
            throw new ForbiddenException("You do not have permission to configure this allocation plan");
        }
        if (experiment.getStatus() != ExperimentStatus.DRAFT) {
            throw new ConflictException("Allocation can only be configured while the experiment is a draft");
        }
        if (experiment.getDesignType() != DesignType.BETWEEN_SUBJECTS) {
            throw new BadRequestException("Allocation plans currently apply only to BETWEEN_SUBJECTS");
        }
    }

    private void validateWeights(List<Group> groups, Map<Long, Integer> weights) {
        if (groups.size() < 2) throw new BadRequestException("Create at least two groups before configuring allocation");
        Set<Long> expected = groups.stream().map(Group::getId).collect(Collectors.toSet());
        if (!expected.equals(weights.keySet())) {
            throw new BadRequestException("Allocation weights must include every experiment group exactly once");
        }
        if (weights.values().stream().anyMatch(weight -> weight == null || weight < 1 || weight > 100)) {
            throw new BadRequestException("Allocation weights must be between 1 and 100");
        }
    }

    private AllocationPlanDTO toDTO(AllocationSpecification specification) {
        List<AllocationArm> arms = armRepository.findBySpecificationIdOrderByArmOrderAsc(specification.getId());
        return new AllocationPlanDTO(specification.getId(), specification.getExperiment().getId(),
                specification.getVersion(), specification.getAlgorithm(), specification.getStatus(),
                specification.getPlannedSampleSize(), specification.getAlgorithmVersion(),
                List.copyOf(specification.getBlockSizes()),
                arms.stream().map(arm -> new AllocationArmDTO(arm.getGroup().getId(), arm.getGroup().getName(),
                        arm.getWeight(), arm.getArmOrder())).toList(),
                Math.toIntExact(slotRepository.countBySpecificationId(specification.getId())),
                Math.toIntExact(slotRepository.countBySpecificationIdAndStatus(
                        specification.getId(), AllocationSlotStatus.CONSUMED)),
                specification.getCreatedAt(), specification.getLockedAt(),
                specification.getExperiment().getStatus() == ExperimentStatus.FINISHED
                        ? specification.getSequenceDigest()
                        : null);
    }

    private void audit(AllocationSpecification specification, Enrollment enrollment, AllocationEventType type,
                       String actor, String details) {
        AllocationAuditEvent event = new AllocationAuditEvent();
        event.setSpecification(specification);
        event.setEnrollment(enrollment);
        event.setEventType(type);
        event.setActor(actor == null || actor.isBlank() ? SYSTEM_ACTOR : actor);
        event.setDetails(details);
        auditRepository.save(event);
    }

    private String sequenceDigest(List<AllocationSequenceGenerator.GeneratedEntry> sequence) {
        StringBuilder canonical = new StringBuilder();
        for (int i = 0; i < sequence.size(); i++) {
            AllocationSequenceGenerator.GeneratedEntry entry = sequence.get(i);
            canonical.append(i + 1).append(':').append(entry.group().getId()).append(':')
                    .append(entry.blockNumber()).append(':').append(entry.blockSize()).append(':')
                    .append(entry.positionInBlock()).append(';');
        }
        return sha256Hex(canonical.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String sha256Hex(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
