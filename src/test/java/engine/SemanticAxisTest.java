package engine;

import model.WordEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SemanticAxisTest {
    private final SpaceManager space = new SpaceManager();

    @BeforeEach
    void setUp() {
        add("cold", -2);
        add("hot", 3);
        add("ice", -4);
        add("snow", -3);
        add("sun", 4);
        add("fire", 5);
    }

    private void add(String word, double x) {
        space.addEntity(new WordEntity(word, new double[]{x, 1}, null));
    }

    @Test
    void distinctAnchorsPreserveScoresOrderingAndAnchorExclusion() {
        var poles = space.getSemanticPoles(" Cold ", " HOT ", 2);
        assertEquals(-10.0, poles.get("anchor_left").get(0).score);
        assertEquals(15.0, poles.get("anchor_right").get(0).score);
        assertEquals(List.of("ice", "snow"), poles.get("left").stream().map(p -> p.word).toList());
        assertEquals(List.of("sun", "fire"), poles.get("right").stream().map(p -> p.word).toList());
        assertEquals(List.of(-20.0, -15.0), poles.get("left").stream().map(p -> p.score).toList());
        assertEquals(List.of(20.0, 25.0), poles.get("right").stream().map(p -> p.score).toList());
    }

    @Test
    void identicalAnchorsAreRejectedAfterNormalization() {
        for (String anchor : List.of("hot", " HOT ")) {
            var error = assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles(anchor, "hot", 2));
            assertEquals("Choose two different words for the semantic axis.", error.getMessage());
        }
    }

    @Test
    void distinctWordsWithIdenticalEmbeddingsAreRejected() {
        add("warm", 3);
        var error = assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles("hot", "warm", 2));
        assertTrue(error.getMessage().contains("identical embeddings"));
    }

    @Test
    void unknownAnchorsAreRejectedOnEitherSide() {
        var error = assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles("unknown", "hot", 2));
        assertTrue(error.getMessage().contains("not found"));
        assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles("hot", "unknown", 2));
    }

    @Test
    void emptyAnchorsRequireTwoWords() {
        var error = assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles(" ", "hot", 2));
        assertEquals("Enter two words for the semantic axis.", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles("hot", "", 2));
        assertThrows(IllegalArgumentException.class, () -> space.getSemanticPoles(null, null, 2));
    }
}
