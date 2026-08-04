package com.research.experimentplatform.service;

import com.research.experimentplatform.model.AllocationArm;
import com.research.experimentplatform.model.AllocationAlgorithm;
import com.research.experimentplatform.model.Group;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class AllocationSequenceGeneratorTest {
    private final AllocationSequenceGenerator generator = new AllocationSequenceGenerator();

    @Test
    void sameEntropyProducesSameSequence() {
        Group control = group(1L, "Control");
        Group treatment = group(2L, "Treatment");
        List<AllocationArm> arms = List.of(arm(control, 1), arm(treatment, 1));
        byte[] entropy = new byte[32];
        for (int i = 0; i < entropy.length; i++) entropy[i] = (byte) i;

        List<Long> first = generator.generate(arms, 50, entropy).stream().map(Group::getId).toList();
        List<Long> second = generator.generate(arms, 50, entropy).stream().map(Group::getId).toList();

        assertEquals(first, second);
        assertEquals(50, first.size());
        assertTrue(first.contains(1L));
        assertTrue(first.contains(2L));
    }

    @Test
    void rejectsNonPositiveWeights() {
        Group valid = group(1L, "Valid arm");
        Group invalid = group(2L, "Invalid arm");
        assertThrows(IllegalArgumentException.class, () -> generator.generate(
                List.of(arm(valid, 1), arm(invalid, 0)), 30, new byte[32]));
    }

    @Test
    void rejectsInsufficientEntropy() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(
                List.of(arm(group(1L, "A"), 1), arm(group(2L, "B"), 1)), 10, new byte[8]));
    }

    @Test
    void variablePermutedBlocksAreDeterministicAndExactlyBalanced() {
        Group control = group(1L, "Control");
        Group treatment = group(2L, "Treatment");
        List<AllocationArm> arms = List.of(arm(control, 1), arm(treatment, 1));
        byte[] entropy = new byte[32];
        for (int i = 0; i < entropy.length; i++) entropy[i] = (byte) (31 - i);

        List<AllocationSequenceGenerator.GeneratedEntry> generated = generator.generatePlan(
                AllocationAlgorithm.PERMUTED_BLOCKS, arms, 100, List.of(4, 6, 8), entropy);
        List<Long> first = generated.stream().map(entry -> entry.group().getId()).toList();
        List<Long> second = generator.generate(AllocationAlgorithm.PERMUTED_BLOCKS, arms, 100,
                List.of(4, 6, 8), entropy).stream().map(Group::getId).toList();

        assertEquals(first, second);
        assertEquals(50, first.stream().filter(id -> id.equals(1L)).count());
        assertEquals(50, first.stream().filter(id -> id.equals(2L)).count());
        Map<Integer, List<AllocationSequenceGenerator.GeneratedEntry>> blocks = generated.stream()
                .collect(Collectors.groupingBy(AllocationSequenceGenerator.GeneratedEntry::blockNumber));
        blocks.values().forEach(block -> {
            assertEquals(block.getFirst().blockSize().intValue(), block.size());
            assertEquals(block.size() / 2, block.stream().filter(entry -> entry.group().getId().equals(1L)).count());
            assertEquals(block.size() / 2, block.stream().filter(entry -> entry.group().getId().equals(2L)).count());
        });
    }

    @Test
    void blocksRespectReducedUnequalRatio() {
        Group treatment = group(1L, "Treatment");
        Group control = group(2L, "Control");
        List<Group> sequence = generator.generate(AllocationAlgorithm.PERMUTED_BLOCKS,
                List.of(arm(treatment, 4), arm(control, 2)), 90, List.of(6, 9, 12), new byte[32]);

        assertEquals(60, sequence.stream().filter(group -> group.getId().equals(1L)).count());
        assertEquals(30, sequence.stream().filter(group -> group.getId().equals(2L)).count());
    }

    @Test
    void blocksRejectIncompatibleSizesAndIncompleteSample() {
        List<AllocationArm> arms = List.of(arm(group(1L, "A"), 2), arm(group(2L, "B"), 1));

        assertThrows(IllegalArgumentException.class, () -> generator.generate(
                AllocationAlgorithm.PERMUTED_BLOCKS, arms, 30, List.of(4, 6), new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(
                AllocationAlgorithm.PERMUTED_BLOCKS, arms, 31, List.of(6, 9), new byte[32]));
    }

    @Test
    void blocksRequireTwoDistinctSizes() {
        List<AllocationArm> arms = List.of(arm(group(1L, "A"), 1), arm(group(2L, "B"), 1));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(
                AllocationAlgorithm.PERMUTED_BLOCKS, arms, 20, List.of(4, 4), new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(
                AllocationAlgorithm.PERMUTED_BLOCKS, arms, 10, List.of(4, 10), new byte[32]));
    }

    private Group group(Long id, String name) {
        Group group = new Group(); group.setId(id); group.setName(name); return group;
    }

    private AllocationArm arm(Group group, int weight) {
        AllocationArm arm = new AllocationArm(); arm.setGroup(group); arm.setWeight(weight); return arm;
    }
}
