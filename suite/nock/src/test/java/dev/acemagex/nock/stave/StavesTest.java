package dev.acemagex.nock.stave;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.stint.api.WorkpieceResult;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** A stave that is not set up says what stood against it. */
class StavesTest {

    @Test
    void everyRefusalHasItsOwnReason() {
        final Map<WorkpieceResult, String> said = Arrays.stream(WorkpieceResult.values()).filter(r -> r != WorkpieceResult.DONE).collect(Collectors.toMap(r -> r, Staves::whyNot));
        assertEquals("nock.stave.no_place", said.remove(WorkpieceResult.NO_ROOM));
        assertEquals("nock.stave.in_the_way", said.remove(WorkpieceResult.IN_THE_WAY));
        said.forEach((result, key) -> assertEquals("nock.not_here", key, result.name()));
    }
}
