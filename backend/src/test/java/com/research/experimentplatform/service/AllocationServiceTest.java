package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.AllocationPlanDTO;
import com.research.experimentplatform.dto.ConfigureAllocationRequest;
import com.research.experimentplatform.exception.ConflictException;
import com.research.experimentplatform.model.*;
import com.research.experimentplatform.repository.*;
import com.research.experimentplatform.security.OwnershipChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AllocationServiceTest {
    @Mock ExperimentRepository experimentRepository;
    @Mock GroupRepository groupRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock AllocationSpecificationRepository specificationRepository;
    @Mock AllocationArmRepository armRepository;
    @Mock AllocationSlotRepository slotRepository;
    @Mock AllocationAuditEventRepository auditRepository;
    @Mock OwnershipChecker ownershipChecker;

    private AllocationService service;
    private Experiment experiment;
    private Group control;
    private Group treatment;

    @BeforeEach
    void setUp() {
        service = new AllocationService(experimentRepository, groupRepository, enrollmentRepository,
                specificationRepository, armRepository, slotRepository, auditRepository,
                new AllocationSequenceGenerator(), ownershipChecker);
        experiment = new Experiment(); experiment.setId(7L); experiment.setDesignType(DesignType.BETWEEN_SUBJECTS);
        experiment.setStatus(ExperimentStatus.DRAFT);
        control = group(11L, "Control"); treatment = group(12L, "Treatment");
    }

    @Test
    void configureCreatesVersionedDraftWithEveryArm() {
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "researcher")).thenReturn(true);
        when(groupRepository.findByExperimentId(7L)).thenReturn(List.of(control, treatment));
        when(specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(anyLong(), any()))
                .thenReturn(Optional.empty());
        when(specificationRepository.findFirstByExperimentIdOrderByVersionDesc(7L)).thenReturn(Optional.empty());
        when(specificationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            AllocationSpecification specification = invocation.getArgument(0); specification.setId(20L); return specification;
        });
        AtomicReference<List<AllocationArm>> savedArms = new AtomicReference<>(List.of());
        when(armRepository.saveAll(any())).thenAnswer(invocation -> {
            List<AllocationArm> arms = new ArrayList<>((List<AllocationArm>) invocation.getArgument(0));
            savedArms.set(arms); return arms;
        });
        when(armRepository.findBySpecificationIdOrderByArmOrderAsc(20L)).thenAnswer(ignored -> savedArms.get());

        Map<Long, Integer> weights = new LinkedHashMap<>(); weights.put(11L, 1); weights.put(12L, 2);
        AllocationPlanDTO result = service.configure(7L,
                new ConfigureAllocationRequest(AllocationAlgorithm.SIMPLE, 90, weights, List.of()), "researcher");

        assertEquals(AllocationPlanStatus.DRAFT, result.status());
        assertEquals(1, result.version());
        assertEquals(List.of(1, 2), result.arms().stream().map(arm -> arm.weight()).toList());
        verify(auditRepository).save(argThat(event -> event.getEventType() == AllocationEventType.PLAN_CONFIGURED));
    }

    @Test
    void configureCreatesPermutedBlockPlanWithSpecificEngineVersion() {
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        when(ownershipChecker.canModify(experiment, "researcher")).thenReturn(true);
        when(groupRepository.findByExperimentId(7L)).thenReturn(List.of(control, treatment));
        when(specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(anyLong(), any()))
                .thenReturn(Optional.empty());
        when(specificationRepository.findFirstByExperimentIdOrderByVersionDesc(7L)).thenReturn(Optional.empty());
        when(specificationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            AllocationSpecification specification = invocation.getArgument(0);
            specification.setId(21L);
            return specification;
        });
        when(armRepository.findBySpecificationIdOrderByArmOrderAsc(21L))
                .thenAnswer(ignored -> specificationArmsFromSave());

        Map<Long, Integer> weights = new LinkedHashMap<>();
        weights.put(11L, 2);
        weights.put(12L, 1);
        AllocationPlanDTO result = service.configure(7L, new ConfigureAllocationRequest(
                AllocationAlgorithm.PERMUTED_BLOCKS, 90, weights, List.of(6, 9, 12)), "researcher");

        assertEquals(AllocationAlgorithm.PERMUTED_BLOCKS, result.algorithm());
        assertEquals(AllocationSequenceGenerator.PERMUTED_BLOCKS_VERSION, result.algorithmVersion());
        assertEquals(List.of(6, 9, 12), result.blockSizes());
    }

    @Test
    void lockGeneratesHiddenSlotsAndDigest() {
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        AllocationSpecification specification = specification(20L, AllocationPlanStatus.DRAFT);
        List<AllocationArm> arms = List.of(arm(specification, control, 1, 1), arm(specification, treatment, 1, 2));
        when(specificationRepository.findFirstByExperimentIdOrderByVersionDesc(7L)).thenReturn(Optional.of(specification));
        when(specificationRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(specification));
        when(enrollmentRepository.findByExperimentId(7L)).thenReturn(List.of());
        when(groupRepository.findByExperimentId(7L)).thenReturn(List.of(control, treatment));
        when(armRepository.findBySpecificationIdOrderByArmOrderAsc(20L)).thenReturn(arms);
        when(slotRepository.countBySpecificationId(20L)).thenReturn(12L);

        AllocationPlanDTO result = service.lock(7L, "principal-investigator");

        assertEquals(AllocationPlanStatus.LOCKED, result.status());
        assertNull(result.sequenceDigest());
        assertNotNull(specification.getSequenceDigest());
        assertEquals(64, specification.getSequenceDigest().length());
        ArgumentCaptor<List<AllocationSlot>> slots = ArgumentCaptor.forClass(List.class);
        verify(slotRepository).saveAll(slots.capture());
        assertEquals(12, slots.getValue().size());
        assertTrue(slots.getValue().stream().allMatch(slot -> slot.getStatus() == AllocationSlotStatus.AVAILABLE));
        verify(auditRepository).save(argThat(event -> event.getEventType() == AllocationEventType.PLAN_LOCKED));
    }

    @Test
    void lockPersistsSecretBlockBoundariesWithoutAddingThemToPlanDto() {
        when(experimentRepository.findById(7L)).thenReturn(Optional.of(experiment));
        AllocationSpecification specification = specification(22L, AllocationPlanStatus.DRAFT);
        specification.setAlgorithm(AllocationAlgorithm.PERMUTED_BLOCKS);
        specification.setAlgorithmVersion(AllocationSequenceGenerator.PERMUTED_BLOCKS_VERSION);
        specification.setPlannedSampleSize(24);
        specification.getBlockSizes().addAll(List.of(4, 6, 8));
        List<AllocationArm> arms = List.of(arm(specification, control, 1, 1), arm(specification, treatment, 1, 2));
        when(specificationRepository.findFirstByExperimentIdOrderByVersionDesc(7L)).thenReturn(Optional.of(specification));
        when(specificationRepository.findByIdForUpdate(22L)).thenReturn(Optional.of(specification));
        when(enrollmentRepository.findByExperimentId(7L)).thenReturn(List.of());
        when(groupRepository.findByExperimentId(7L)).thenReturn(List.of(control, treatment));
        when(armRepository.findBySpecificationIdOrderByArmOrderAsc(22L)).thenReturn(arms);
        when(slotRepository.countBySpecificationId(22L)).thenReturn(24L);

        AllocationPlanDTO result = service.lock(7L, "principal-investigator");

        ArgumentCaptor<List<AllocationSlot>> slots = ArgumentCaptor.forClass(List.class);
        verify(slotRepository).saveAll(slots.capture());
        assertEquals(List.of(4, 6, 8), result.blockSizes());
        assertEquals(24, slots.getValue().size());
        assertTrue(slots.getValue().stream().allMatch(slot -> slot.getBlockNumber() != null
                && slot.getBlockSize() != null && slot.getPositionInBlock() != null));
        Map<Integer, List<AllocationSlot>> byBlock = slots.getValue().stream()
                .collect(java.util.stream.Collectors.groupingBy(AllocationSlot::getBlockNumber));
        byBlock.values().forEach(block -> assertEquals(block.getFirst().getBlockSize().intValue(), block.size()));
    }

    @Test
    void consumeMakesSlotImmutableAndAuditable() {
        AllocationSpecification specification = specification(20L, AllocationPlanStatus.LOCKED);
        AllocationSlot slot = new AllocationSlot(); slot.setSpecification(specification); slot.setGroup(control);
        slot.setSlotOrder(3); slot.setStatus(AllocationSlotStatus.AVAILABLE);
        Participant participant = new Participant(); participant.setId(44L);
        Enrollment enrollment = new Enrollment(); enrollment.setId(55L); enrollment.setParticipant(participant);

        service.consume(slot, enrollment);

        assertEquals(AllocationSlotStatus.CONSUMED, slot.getStatus());
        assertSame(enrollment, slot.getEnrollment());
        assertNotNull(slot.getConsumedAt());
        verify(auditRepository).save(argThat(event -> event.getEventType() == AllocationEventType.PARTICIPANT_RANDOMIZED
                && event.getEnrollment() == enrollment));
        assertThrows(ConflictException.class, () -> service.consume(slot, enrollment));
    }

    @Test
    void lockedPlanRejectsExplicitAssignment() {
        when(specificationRepository.findFirstByExperimentIdAndStatusOrderByVersionDesc(
                7L, AllocationPlanStatus.LOCKED)).thenReturn(Optional.of(specification(20L, AllocationPlanStatus.LOCKED)));
        assertThrows(ConflictException.class, () -> service.validateExplicitAssignment(experiment));
    }

    private AllocationSpecification specification(Long id, AllocationPlanStatus status) {
        AllocationSpecification specification = new AllocationSpecification(); specification.setId(id);
        specification.setExperiment(experiment); specification.setVersion(1); specification.setStatus(status);
        specification.setAlgorithm(AllocationAlgorithm.SIMPLE); specification.setPlannedSampleSize(12);
        specification.setAlgorithmVersion(AllocationSequenceGenerator.ALGORITHM_VERSION);
        specification.setCreatedBy("researcher"); return specification;
    }

    @SuppressWarnings("unchecked")
    private List<AllocationArm> specificationArmsFromSave() {
        ArgumentCaptor<List<AllocationArm>> captor = ArgumentCaptor.forClass(List.class);
        verify(armRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private AllocationArm arm(AllocationSpecification specification, Group group, int weight, int order) {
        AllocationArm arm = new AllocationArm(); arm.setSpecification(specification); arm.setGroup(group);
        arm.setWeight(weight); arm.setArmOrder(order); return arm;
    }

    private Group group(Long id, String name) {
        Group group = new Group(); group.setId(id); group.setName(name); group.setExperiment(experiment); return group;
    }
}
