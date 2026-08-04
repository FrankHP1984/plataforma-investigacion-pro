package com.research.experimentplatform.service;

import com.research.experimentplatform.model.AllocationArm;
import com.research.experimentplatform.model.AllocationAlgorithm;
import com.research.experimentplatform.model.Group;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Generador estable de las secuencias SIMPLE_V1 y PERMUTED_BLOCKS_V1. La entropia real se crea
 * fuera de esta clase; esta transformacion determinista permite probar cada version con vectores
 * conocidos sin depender del proveedor de SecureRandom o de la version de la JVM.
 */
@Component
public class AllocationSequenceGenerator {
    public static final String SIMPLE_VERSION = "EPISTELARIS_SIMPLE_V1";
    public static final String PERMUTED_BLOCKS_VERSION = "EPISTELARIS_PERMUTED_BLOCKS_V1";
    /** Kept as an alias for compatibility with the first engine version. */
    public static final String ALGORITHM_VERSION = SIMPLE_VERSION;

    public List<Group> generate(List<AllocationArm> arms, int size, byte[] entropy) {
        return generate(AllocationAlgorithm.SIMPLE, arms, size, List.of(), entropy);
    }

    public List<Group> generate(AllocationAlgorithm algorithm, List<AllocationArm> arms, int size,
                                List<Integer> blockSizes, byte[] entropy) {
        return generatePlan(algorithm, arms, size, blockSizes, entropy).stream()
                .map(GeneratedEntry::group).toList();
    }

    public List<GeneratedEntry> generatePlan(AllocationAlgorithm algorithm, List<AllocationArm> arms, int size,
                                             List<Integer> blockSizes, byte[] entropy) {
        validateConfiguration(algorithm, arms, size, blockSizes);
        HashCounterRandom random = new HashCounterRandom(entropy);
        return switch (algorithm) {
            case SIMPLE -> generateSimple(arms, size, random);
            case PERMUTED_BLOCKS -> generatePermutedBlocks(arms, size, blockSizes, random);
        };
    }

    public String versionFor(AllocationAlgorithm algorithm) {
        return switch (algorithm) {
            case SIMPLE -> SIMPLE_VERSION;
            case PERMUTED_BLOCKS -> PERMUTED_BLOCKS_VERSION;
        };
    }

    public void validateConfiguration(AllocationAlgorithm algorithm, List<AllocationArm> arms, int size,
                                      List<Integer> blockSizes) {
        if (algorithm == null) throw new IllegalArgumentException("Allocation algorithm is required");
        if (arms == null || arms.size() < 2) throw new IllegalArgumentException("At least two arms are required");
        if (size < 1) throw new IllegalArgumentException("Sequence size must be positive");
        if (arms.stream().anyMatch(arm -> arm.getWeight() == null || arm.getWeight() <= 0)) {
            throw new IllegalArgumentException("Every allocation weight must be positive");
        }
        int totalWeight = arms.stream().mapToInt(AllocationArm::getWeight).sum();
        if (totalWeight <= 0) throw new IllegalArgumentException("Allocation weights must be positive");

        List<Integer> sizes = blockSizes == null ? List.of() : blockSizes;
        if (algorithm == AllocationAlgorithm.SIMPLE) {
            if (!sizes.isEmpty()) throw new IllegalArgumentException("Simple allocation does not use block sizes");
            return;
        }
        if (sizes.size() < 2 || new LinkedHashSet<>(sizes).size() != sizes.size()) {
            throw new IllegalArgumentException("Permuted blocks require at least two distinct block sizes");
        }
        int ratioUnits = reducedRatioUnits(arms);
        if (sizes.stream().anyMatch(blockSize -> blockSize == null || blockSize < 2
                || blockSize > 1000 || blockSize % ratioUnits != 0)) {
            throw new IllegalArgumentException("Every block size must be between 2 and 1000 and divisible by the reduced allocation ratio");
        }
        if (!isReachable(size, sizes)) {
            throw new IllegalArgumentException("Planned sample size cannot be composed from complete permitted blocks");
        }
        boolean[] reachable = reachableRemainders(size, sizes);
        long feasibleFirstSizes = sizes.stream()
                .filter(blockSize -> blockSize <= size && reachable[size - blockSize])
                .count();
        if (feasibleFirstSizes < 2) {
            throw new IllegalArgumentException("Planned sample size must permit at least two possible block sizes");
        }
    }

    private List<GeneratedEntry> generateSimple(List<AllocationArm> arms, int size, HashCounterRandom random) {
        int totalWeight = arms.stream().mapToInt(AllocationArm::getWeight).sum();
        List<GeneratedEntry> sequence = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            long draw = random.nextLong(totalWeight);
            int cumulative = 0;
            for (AllocationArm arm : arms) {
                cumulative += arm.getWeight();
                if (draw < cumulative) {
                    sequence.add(new GeneratedEntry(arm.getGroup(), null, null, null));
                    break;
                }
            }
        }
        return sequence;
    }

    private List<GeneratedEntry> generatePermutedBlocks(List<AllocationArm> arms, int size,
                                                        List<Integer> blockSizes, HashCounterRandom random) {
        int weightGcd = arms.stream().mapToInt(AllocationArm::getWeight).reduce(this::gcd).orElse(1);
        int ratioUnits = arms.stream().mapToInt(arm -> arm.getWeight() / weightGcd).sum();
        boolean[] reachable = reachableRemainders(size, blockSizes);
        List<GeneratedEntry> sequence = new ArrayList<>(size);
        int remaining = size;
        int blockNumber = 1;
        while (remaining > 0) {
            int currentRemaining = remaining;
            List<Integer> candidates = blockSizes.stream()
                    .filter(blockSize -> blockSize <= currentRemaining && reachable[currentRemaining - blockSize])
                    .toList();
            int blockSize = candidates.get((int) random.nextLong(candidates.size()));
            int multiplier = blockSize / ratioUnits;
            List<Group> block = new ArrayList<>(blockSize);
            for (AllocationArm arm : arms) {
                int assignments = (arm.getWeight() / weightGcd) * multiplier;
                block.addAll(Collections.nCopies(assignments, arm.getGroup()));
            }
            for (int i = block.size() - 1; i > 0; i--) {
                Collections.swap(block, i, (int) random.nextLong(i + 1L));
            }
            for (int position = 0; position < block.size(); position++) {
                sequence.add(new GeneratedEntry(block.get(position), blockNumber, blockSize, position + 1));
            }
            remaining -= blockSize;
            blockNumber++;
        }
        return sequence;
    }

    private int reducedRatioUnits(List<AllocationArm> arms) {
        int weightGcd = arms.stream().mapToInt(AllocationArm::getWeight).reduce(this::gcd).orElse(1);
        return arms.stream().mapToInt(arm -> arm.getWeight() / weightGcd).sum();
    }

    private int gcd(int left, int right) {
        int a = Math.abs(left);
        int b = Math.abs(right);
        while (b != 0) {
            int remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }

    private boolean isReachable(int size, List<Integer> blockSizes) {
        return reachableRemainders(size, blockSizes)[size];
    }

    private boolean[] reachableRemainders(int size, List<Integer> blockSizes) {
        boolean[] reachable = new boolean[size + 1];
        reachable[0] = true;
        for (int value = 1; value <= size; value++) {
            for (Integer blockSize : blockSizes) {
                if (blockSize != null && blockSize <= value && reachable[value - blockSize]) {
                    reachable[value] = true;
                    break;
                }
            }
        }
        return reachable;
    }

    public record GeneratedEntry(Group group, Integer blockNumber, Integer blockSize, Integer positionInBlock) {}

    private static final class HashCounterRandom {
        private final byte[] seed;
        private long counter;

        private HashCounterRandom(byte[] seed) {
            if (seed == null || seed.length < 16) throw new IllegalArgumentException("Entropy is too short");
            this.seed = seed.clone();
        }

        private long nextLong(long bound) {
            if (bound <= 0) throw new IllegalArgumentException("Bound must be positive");
            long bits;
            long value;
            do {
                bits = nextRawLong() >>> 1;
                value = bits % bound;
            } while (bits - value + (bound - 1) < 0L);
            return value;
        }

        private long nextRawLong() {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                digest.update(seed);
                digest.update(ByteBuffer.allocate(Long.BYTES).putLong(counter++).array());
                return ByteBuffer.wrap(digest.digest()).getLong();
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 is not available", e);
            }
        }
    }
}
