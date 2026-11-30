package engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatasetLoadingTest {
    @TempDir Path directory;
    private final GsonDataLoader loader = new GsonDataLoader();
    private final LatentSpaceEngine engine = new LatentSpaceEngine();
    private static final String FULL = "[{\"word\":\"café\",\"vector\":[1,2]}]";
    private static final String PCA = "[{\"word\":\"café\",\"vector\":[3]}]";

    private void writePair(String full, String pca) throws IOException {
        Files.writeString(directory.resolve("full_vectors.json"), full);
        Files.writeString(directory.resolve("pca_vectors.json"), pca);
    }

    @Test
    void classpathPairJoinsByIdentifierAndPreservesFullTableOrder() throws IOException {
        var entities = loader.loadResources("/paired/full.json", "pca.json");
        assertEquals(List.of("café", "tea"), entities.stream().map(e -> e.getIdentifier()).toList());
        assertArrayEquals(new double[]{1, 2, 3}, entities.get(0).getFullVector());
        assertArrayEquals(new double[]{9, 10}, entities.get(0).getPCAVector());
        assertArrayEquals(new double[]{7, 8}, entities.get(1).getPCAVector());
    }

    @Test
    void eitherMissingResourceNamesTheMissingFile() {
        assertTrue(assertThrows(IOException.class, () -> loader.loadResources("/paired/missing-full.json", "pca.json"))
                .getMessage().contains("missing-full.json"));
        assertTrue(assertThrows(IOException.class, () -> loader.loadResources("/paired/full.json", "missing-pca.json"))
                .getMessage().contains("missing-pca.json"));
    }

    @Test
    void explicitExternalPathsCanUseDifferentFilenames() throws IOException {
        Path full = Files.writeString(directory.resolve("original.json"), FULL);
        Path pca = Files.writeString(directory.resolve("projection.json"), PCA);
        var result = loader.loadEntities(full.toString(), pca.toString());
        assertEquals("café", result.get(0).getIdentifier());
        assertArrayEquals(new double[]{3}, result.get(0).getPCAVector());
    }

    @Test
    void completeExternalPairOverridesBundleAndReplacesPreviousVocabulary() throws IOException {
        writePair(FULL, PCA);
        engine.initialize(directory);
        assertEquals(1, engine.getSpaceManager().getAllEntities().size());
        assertNotNull(engine.getSpaceManager().getEntity("café"));
        writePair(FULL.replace("café", "other"), PCA.replace("café", "other"));
        engine.initialize(directory);
        assertNull(engine.getSpaceManager().getEntity("café"));
        assertNotNull(engine.getSpaceManager().getEntity("other"));
    }

    @Test
    void incompleteExternalPairFailsInBothDirections() throws IOException {
        Path full = Files.writeString(directory.resolve("full_vectors.json"), FULL);
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("both"));
        Files.delete(full);
        Files.writeString(directory.resolve("pca_vectors.json"), PCA);
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("both"));
    }

    @Test
    void malformedOverrideFailsWithoutFallingBackOrPublishingPartialData() throws IOException {
        writePair(FULL, PCA);
        engine.initialize(directory);
        var original = engine.getSpaceManager().getEntity("café");
        for (String bad : List.of("[{", "[{word:'bad',vector:[1]}]", PCA + " []")) {
            writePair(FULL, bad);
            assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("pca_vectors.json"));
            assertSame(original, engine.getSpaceManager().getEntity("café"));
        }
    }

    @Test
    void mismatchedVocabulariesIdentifyTheUnpairedWord() throws IOException {
        writePair(FULL, PCA.replace("café", "tea"));
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("café"));
        writePair(FULL, PCA.replace("}]", "},{\"word\":\"tea\",\"vector\":[1]}]"));
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("tea"));
    }

    @Test
    void identifiersMustBeNonblankAndUniqueInTheCaseInsensitiveRegistry() throws IOException {
        writePair(FULL.replace("}]", "},{\"word\":\"CAFÉ\",\"vector\":[1,2]}]"), PCA);
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("Duplicate"));
        writePair(FULL, PCA.replace("café", " "));
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("identifier"));
    }

    @Test
    void invalidDimensionsAndNonfiniteCoordinatesAreRejected() throws IOException {
        for (String vector : List.of("[]", "null", "[1,2,3]", "[1e999]")) {
            writePair(FULL, PCA.replace("[3]", vector));
            assertThrows(IOException.class, () -> engine.initialize(directory), vector);
        }
        writePair(FULL.replace("}]", "},{\"word\":\"tea\",\"vector\":[1]}]"), PCA);
        assertTrue(assertThrows(IOException.class, () -> engine.initialize(directory)).getMessage().contains("dimension"));
    }

    @Test
    void emptyExternalDirectoryLoadsActualBundleWithoutGeneratingFiles() throws IOException {
        engine.initialize(directory);
        var words = engine.getSpaceManager().getAllEntities();
        assertEquals(5000, words.size());
        assertTrue(words.stream().allMatch(e -> e.getFullVector().length == 100 && e.getPCAVector().length == 50));
        try (var files = Files.list(directory)) {
            assertEquals(0, files.count());
        }
    }
}
