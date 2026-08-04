package com.research.experimentplatform.service;

import com.research.experimentplatform.model.SequenceMethod;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CounterbalanceSequenceGeneratorTest {
    private final CounterbalanceSequenceGenerator generator = new CounterbalanceSequenceGenerator();

    @Test
    void latinSquare_equilibraCadaCondicionEnCadaPosicion() {
        List<List<Integer>> sequences = generator.generate(4, SequenceMethod.LATIN_SQUARE, 42L);
        assertEquals(4, sequences.size());
        for (List<Integer> sequence : sequences) assertEquals(4, new HashSet<>(sequence).size());
        for (int position = 0; position < 4; position++) {
            HashSet<Integer> atPosition = new HashSet<>();
            for (List<Integer> sequence : sequences) atPosition.add(sequence.get(position));
            assertEquals(4, atPosition.size());
        }
    }

    @Test
    void williams_conNumeroImparIncluyeSecuenciasInversasYEsReproducible() {
        List<List<Integer>> first = generator.generate(3, SequenceMethod.WILLIAMS, 987L);
        List<List<Integer>> second = generator.generate(3, SequenceMethod.WILLIAMS, 987L);
        assertEquals(6, first.size());
        assertEquals(first, second);
    }

    @Test
    void fixed_respetaElOrdenDeclarado() {
        assertEquals(List.of(List.of(0, 1, 2)), generator.generate(3, SequenceMethod.FIXED, 999L));
    }
}
