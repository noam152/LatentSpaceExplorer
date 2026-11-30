import engine.LatentSpaceEngine;
import engine.SpaceManager;
import gui.LatentSpaceView;
import math.CosineDistance;
import math.EuclideanDistance;
import math.IDistanceStrategy;
import state.State3D;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Standalone comparison harness. Run from the repository root against either revision's classes. */
class NeighborBench {
    private static final int WARMUP = 24;
    private static final int BATCHES = 7;
    private static final int PER_BATCH = 12;
    private static final String[] WORDS = {"king", "water", "computer"};
    private static final CountingMetric EUCLIDEAN = new CountingMetric(new EuclideanDistance());
    private static final CountingMetric COSINE = new CountingMetric(new CosineDistance());
    private static volatile Object result;

    private static final class CountingMetric implements IDistanceStrategy {
        private final IDistanceStrategy delegate;
        private long calls;

        CountingMetric(IDistanceStrategy delegate) {
            this.delegate = delegate;
        }

        // Also compiles against Phase 1, whose strategy interface has no cache capability.
        public boolean supportsResultCaching() {
            return true;
        }

        @Override
        public double calculateDistance(double[] a, double[] b) {
            calls++;
            return delegate.calculateDistance(a, b);
        }
    }

    public static void main(String[] args) throws Exception {
        var engine = new LatentSpaceEngine();
        engine.initialize();
        var space = engine.getSpaceManager();
        System.out.println("vocabulary=" + space.getAllEntities().size());
        System.out.println("ordered_ids=" + orderedResultDigest(space));
        space.setStrategy(EUCLIDEAN);
        measure("word-cycle", i -> result = space.getKNearestNeighbors(WORDS[i % WORDS.length], 5));
        measure("repeat-king", i -> result = space.getKNearestNeighbors("king", 5));
        measure("change-k", i -> {
            space.setKNeighbors(i % 2 == 0 ? 5 : 25);
            result = space.getKNearestNeighbors("king", space.getKNeighbors());
        });
        measure("change-metric", i -> {
            space.setStrategy(i % 2 == 0 ? EUCLIDEAN : COSINE);
            result = space.getKNearestNeighbors("king", 5);
        });
        space.setStrategy(COSINE);
        measure("cosine-word-cycle", i -> result = space.getKNearestNeighbors(WORDS[i % WORDS.length], 5));
        space.setStrategy(EUCLIDEAN);
        space.setKNeighbors(5);
        SwingUtilities.invokeAndWait(() -> measureCameraUpdates(space));
    }

    private static String orderedResultDigest(SpaceManager space) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        for (var metric : List.of(EUCLIDEAN, COSINE)) {
            space.setStrategy(metric);
            for (String word : WORDS) {
                for (int k : new int[]{1, 5, 25, 50, 5000}) {
                    for (var neighbor : space.getKNearestNeighbors(word, k)) {
                        digest.update(neighbor.getIdentifier().getBytes(StandardCharsets.UTF_8));
                        digest.update((byte) 0);
                    }
                    digest.update((byte) 0xff);
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void measureCameraUpdates(SpaceManager space) {
        space.setProjectionState(new State3D());
        var view = new LatentSpaceView(space);
        view.setSize(640, 480);
        view.searchAndSelectWord("king");
        // Reproduce the sidebar query on notification; paint the actual canvas on the Swing EDT.
        space.addObserver(() -> result = space.getKNearestNeighbors(view.getSelectedWord(), space.getKNeighbors()));
        var image = new BufferedImage(640, 480, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            measure("camera+sidebar-query+paint", i -> {
                space.setRotationY(i * 0.01);
                view.paint(graphics);
            });
        } finally {
            graphics.dispose();
        }
    }

    private static void measure(String name, IntConsumer operation) {
        for (int i = 0; i < WARMUP; i++) operation.accept(i);
        long initialCalls = EUCLIDEAN.calls + COSINE.calls;
        double[] batchMicros = new double[BATCHES];
        for (int batch = 0; batch < BATCHES; batch++) {
            long start = System.nanoTime();
            for (int j = 0; j < PER_BATCH; j++) operation.accept(batch * PER_BATCH + j);
            batchMicros[batch] = (System.nanoTime() - start) / (1000.0 * PER_BATCH);
        }
        Arrays.sort(batchMicros);
        long calls = EUCLIDEAN.calls + COSINE.calls - initialCalls;
        System.out.printf(Locale.ROOT, "%s median_us=%.3f range_us=%.3f..%.3f mean_distances=%.2f%n",
                name, batchMicros[BATCHES / 2], batchMicros[0], batchMicros[BATCHES - 1],
                (double) calls / (BATCHES * PER_BATCH));
    }
}
