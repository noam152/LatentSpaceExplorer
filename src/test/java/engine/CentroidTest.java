package engine;

import math.CosineDistance;
import model.WordEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CentroidTest {
    private final SpaceManager space = new SpaceManager();

    @BeforeEach
    void setUp() {
        add("east", 2, 0);
        add("north", 0, 2);
        add("near", 1, 1.1);
        add("aligned", 4, 4);
    }

    private void add(String name, double x, double y) {
        space.addEntity(new WordEntity(name, new double[]{x, y}, null));
    }

    @Test
    void validInputsUseTheCurrentMetric() {
        var words = List.of("east", "north");
        var result = space.analyzeCentroid(words);
        assertEquals(words, result.validWords());
        assertTrue(result.missingWords().isEmpty());
        assertEquals("near", result.closestWord().getIdentifier());
        space.setStrategy(new CosineDistance());
        assertEquals("aligned", space.calculateCentroid(words).getIdentifier());
    }

    @Test
    void mixedInputReportsEveryMissingWordAndUsesOnlyValidWords() {
        var result = space.analyzeCentroid(List.of(" EAST ", " absent ", "", "NorTh", "unknown"));
        assertEquals(List.of("east", "north"), result.validWords());
        assertEquals(List.of("absent", "unknown"), result.missingWords());
        assertSame(space.calculateCentroid(List.of("east", "north")), result.closestWord());
    }

    @Test
    void repeatedInputsContributeRepeatedlyToTheMean() {
        add("weighted", 4.0 / 3.0, 2.0 / 3.0);
        var result = space.analyzeCentroid(List.of("East", " east", "north"));
        assertEquals(List.of("east", "east", "north"), result.validWords());
        assertEquals("weighted", result.closestWord().getIdentifier());
    }

    @Test
    void inputWordsCannotBecomeTheirOwnClosestEligibleWord() {
        var only = new SpaceManager();
        only.addEntity(new WordEntity("east", new double[]{2, 0}, null));
        assertNull(only.analyzeCentroid(List.of("east")).closestWord());
    }

    @Test
    void allMissingInputsAreNamedInTheValidationMessage() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> space.analyzeCentroid(List.of(" absent ", "unknown")));
        assertEquals("No input words were found in the vocabulary: absent, unknown", error.getMessage());
    }

    @Test
    void emptyInputRequiresAtLeastOneWord() {
        for (var words : List.of(List.<String>of(), List.of("", "  "))) {
            var error = assertThrows(IllegalArgumentException.class, () -> space.analyzeCentroid(words));
            assertEquals("Enter at least one word.", error.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> space.analyzeCentroid(null));
        assertNull(space.calculateCentroid(List.of()));
    }
}
