package engine;

import math.CosineDistance;
import model.ILatentEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.*;

/** Run after packaging with mvn -Dtest=PackagedDatasetIT test. */
class PackagedDatasetIT {
    private static final Path TARGET = Path.of("target").toAbsolutePath();
    private static final String ARTIFACT = "LatentSpaceExplorer-1.0-SNAPSHOT";
    private static final Path ASSEMBLY = TARGET.resolve(ARTIFACT + "-jar-with-dependencies.jar");

    @Test
    void bothJarsContainOneByteIdenticalCopyOfEachCanonicalResource() throws Exception {
        for (Path artifact : List.of(TARGET.resolve(ARTIFACT + ".jar"), ASSEMBLY)) {
            try (JarFile jar = new JarFile(artifact.toFile())) {
                for (String name : List.of("full_vectors.json", "pca_vectors.json")) {
                    assertEquals(1, jar.stream().filter(entry -> entry.getName().equals(name)).count(), name);
                    try (var bundled = jar.getInputStream(jar.getJarEntry(name));
                         var canonical = Files.newInputStream(Path.of("src/main/resources", name))) {
                        assertEquals(hash(canonical), hash(bundled), artifact + " " + name);
                    }
                }
            }
        }
    }

    private static String hash(InputStream stream) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(stream.readAllBytes()));
    }

    @Test
    void assemblyInitializesOutsideCheckoutAndPreservesSemanticResults(@TempDir Path temp) throws Exception {
        Path outside = Files.createDirectory(temp.resolve("empty"));
        assertFalse(outside.startsWith(Path.of("").toAbsolutePath()));
        String classpath = ASSEMBLY + File.pathSeparator + TARGET.resolve("test-classes");
        String java = ProcessHandle.current().info().command().orElseThrow();
        var builder = new ProcessBuilder(java, "-Djava.awt.headless=true", "-cp", classpath, Probe.class.getName());
        Path log = temp.resolve("output.txt");
        builder.directory(outside.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("PATH", outside.toString());
        Process process = builder.start();
        try {
            assertTrue(process.waitFor(60, TimeUnit.SECONDS), "Packaged initialization timed out");
            String output = Files.readString(log);
            assertEquals(0, process.exitValue(), output);
            for (String expected : List.of("Loaded bundled embedding data.", "count=5000",
                    "analogy=queen", "centroid=green", "euclidean=[prince, queen, brother, son, kingdom]",
                    "cosine=[prince, queen, son, brother, kingdom]",
                    "left=[chart@-0x1.7ae45eea48867p3, albums@-0x1.6a46c0bea81f9p3, singles@-0x1.61c903a011979p3]",
                    "right=[serbs@0x1.44c788c4ddc33p3, nazi@0x1.4651ee6912e84p3, soviet@0x1.5b47b53d6a5c9p3]")) {
                assertTrue(output.contains(expected), output);
            }
            try (var entries = Files.list(outside)) {
                assertEquals(0, entries.count());
            }
        } finally {
            process.destroyForcibly();
        }
    }

    /** Runs in a fresh JVM with only the assembly and test classes on its classpath. */
    public static class Probe {
        public static void main(String[] args) throws Exception {
            var engine = new LatentSpaceEngine();
            engine.initialize();
            var space = engine.getSpaceManager();
            System.out.println("count=" + space.getAllEntities().size());
            System.out.println("analogy=" + space.calculateAnalogy("king", "man", "woman").getIdentifier());
            System.out.println("centroid=" + space.calculateCentroid(List.of("apple", "orange")).getIdentifier());
            System.out.println("euclidean=" + space.getKNearestNeighbors("king", 5).stream().map(ILatentEntity::getIdentifier).toList());
            space.setStrategy(new CosineDistance());
            System.out.println("cosine=" + space.getKNearestNeighbors("king", 5).stream().map(ILatentEntity::getIdentifier).toList());
            var poles = space.getSemanticPoles("hot", "cold", 3);
            for (String side : List.of("left", "right")) {
                System.out.println(side + "=" + poles.get(side).stream().map(p -> p.word + "@" + Double.toHexString(p.score)).toList());
            }
        }
    }
}
