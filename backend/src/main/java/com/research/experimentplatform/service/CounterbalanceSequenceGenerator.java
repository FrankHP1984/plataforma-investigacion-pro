package com.research.experimentplatform.service;

import com.research.experimentplatform.model.SequenceMethod;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

@Component
public class CounterbalanceSequenceGenerator {

    public List<List<Integer>> generate(int levelCount, SequenceMethod method, long seed) {
        if (levelCount < 2) throw new IllegalArgumentException("At least two levels are required");
        List<Integer> base = new ArrayList<>();
        for (int i = 0; i < levelCount; i++) base.add(i);
        if (method == SequenceMethod.FIXED) return List.of(List.copyOf(base));
        Collections.shuffle(base, new Random(seed));

        List<List<Integer>> latin = new ArrayList<>();
        List<Integer> first = method == SequenceMethod.WILLIAMS
                ? williamsFirstRow(levelCount)
                : java.util.stream.IntStream.range(0, levelCount).boxed().toList();
        for (int row = 0; row < levelCount; row++) {
            List<Integer> sequence = new ArrayList<>();
            for (Integer value : first) sequence.add(base.get((value + row) % levelCount));
            latin.add(sequence);
        }
        if (method == SequenceMethod.WILLIAMS && levelCount % 2 != 0) {
            List<List<Integer>> reversals = latin.stream().map(sequence -> {
                List<Integer> reversed = new ArrayList<>(sequence);
                Collections.reverse(reversed);
                return reversed;
            }).toList();
            latin.addAll(reversals);
        }
        return latin;
    }

    private List<Integer> williamsFirstRow(int n) {
        List<Integer> row = new ArrayList<>();
        row.add(0);
        for (int step = 1; step < n; step++) {
            row.add(step % 2 == 1 ? (step + 1) / 2 : n - step / 2);
        }
        return row;
    }
}
