package engine;

import math.CosineDistance;
import math.EuclideanDistance;
import math.IDistanceStrategy;
import model.ILatentEntity;
import model.WordEntity;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class NearestNeighborTest {
    private final SpaceManager space = new SpaceManager();

    private ILatentEntity add(String word, double... vector) {
        var entity = new WordEntity(word, vector, null);
        space.addEntity(entity);
        return entity;
    }

    private static class CountingDistance extends EuclideanDistance {
        int calls;
        final Set<double[]> candidates = Collections.newSetFromMap(new IdentityHashMap<>());

        @Override
        public boolean supportsResultCaching() { return true; }

        @Override
        public double calculateDistance(double[] target, double[] candidate) {
            calls++;
            candidates.add(candidate);
            return super.calculateDistance(target, candidate);
        }
    }

    // Oracle taken from the Phase 1 heap algorithm, including its comparator and iteration order.
    private List<ILatentEntity> originalNeighbors(String word, int k, IDistanceStrategy metric) {
        var target = space.getEntity(word);
        var queue = new PriorityQueue<ILatentEntity>((a, b) -> Double.compare(
                metric.calculateDistance(target.getFullVector(), a.getFullVector()),
                metric.calculateDistance(target.getFullVector(), b.getFullVector())));
        for (var entity : space.getAllEntities()) {
            if (!entity.getIdentifier().equalsIgnoreCase(word)) queue.add(entity);
        }
        var result = new ArrayList<ILatentEntity>();
        while (result.size() < k && !queue.isEmpty()) result.add(queue.remove());
        return result;
    }

    @Test
    void euclideanAndCosineChooseDifferentExpectedNeighbors() {
        add("selected", 1, 0);
        var close = add("near", 1, 0.25);
        var aligned = add("aligned", 5, 0);
        assertEquals(List.of(close, aligned), space.getKNearestNeighbors("SELECTED", 5));
        space.setStrategy(new CosineDistance());
        assertEquals(List.of(aligned, close), space.getKNearestNeighbors("selected", 5));
    }

    @Test
    void matchesOriginalHeapIncludingTiesAcrossTheKBoundary() {
        add("target", 1, 0);
        for (int i = 0; i < 12; i++) add("candidate" + i, i % 3, i % 2);
        for (var metric : List.of(new EuclideanDistance(), new CosineDistance())) {
            space.setStrategy(metric);
            for (int k : new int[]{1, 3, 7, 12, Integer.MAX_VALUE}) {
                var original = originalNeighbors("target", k, metric);
                assertEquals(original, space.getKNearestNeighbors("target", k));
                assertEquals(original, space.getKNearestNeighbors("TARGET", k));
            }
        }
    }

    @Test
    void emptyMissingSingletonAndNonpositiveKHaveNoNeighbors() {
        assertTrue(space.getKNearestNeighbors("unknown", 2).isEmpty());
        add("target", 1);
        assertTrue(space.getKNearestNeighbors("target", 2).isEmpty());
        var other = add("other", 2);
        assertTrue(space.getKNearestNeighbors("missing", 2).isEmpty());
        assertTrue(space.getKNearestNeighbors("target", 0).isEmpty());
        assertTrue(space.getKNearestNeighbors("target", -3).isEmpty());
        assertEquals(List.of(other), space.getKNearestNeighbors("target", Integer.MAX_VALUE));
    }

    @Test
    void computesEachEligibleDistanceOnceAndKeepsReturnedListsIndependent() {
        var target = add("target", 2);
        var first = add("first", 3);
        add("second", 5);
        add("third", 6);
        var metric = new CountingDistance();
        space.setStrategy(metric);
        var miss = space.getKNearestNeighbors("target", 1);
        assertEquals(3, metric.calls);
        assertEquals(3, metric.candidates.size());
        assertFalse(metric.candidates.contains(target.getFullVector()));
        miss.clear();
        var hit = space.getKNearestNeighbors("TARGET", 1);
        assertEquals(List.of(first), hit);
        hit.clear();
        assertEquals(List.of(first), space.getKNearestNeighbors("target", 1));
        assertEquals(3, metric.calls);
    }

    @Test
    void changingWordKOrMetricRecomputesBeforeObserversReadResults() {
        add("one", 1);
        add("two", 2);
        add("three", 3);
        var metric = new CountingDistance();
        space.setStrategy(metric);
        space.getKNearestNeighbors("one", 1);
        space.getKNearestNeighbors("two", 1);
        space.getKNearestNeighbors("one", 1);
        assertEquals(6, metric.calls);
        space.getKNearestNeighbors("one", 2);
        assertEquals(8, metric.calls);
        space.addObserver(() -> space.getKNearestNeighbors("one", space.getKNeighbors()));
        space.setKNeighbors(2);
        assertEquals(10, metric.calls);
        var replacement = new CountingDistance();
        space.setStrategy(replacement);
        assertEquals(2, replacement.calls);
        space.getKNearestNeighbors("one", 2);
        assertEquals(2, replacement.calls);
    }

    @Test
    void additionsReplacementsAndLiveCollectionRemovalsInvalidateResults() {
        add("target", 0);
        var far = add("far", 10);
        assertEquals(List.of(far), space.getKNearestNeighbors("target", 1));
        var near = add("near", 1);
        assertEquals(List.of(near), space.getKNearestNeighbors("target", 1));
        space.setEntities(List.of(new WordEntity("near", new double[]{20}, null)));
        assertEquals(List.of(far), space.getKNearestNeighbors("target", 1));
        space.getAllEntities().remove(far);
        assertEquals(List.of(space.getEntity("near")), space.getKNearestNeighbors("target", 1));
    }

    @Test
    void editsThroughConstructorAndGetterArraysInvalidateCachedNeighbors() {
        double[] original = {0};
        add("target", original);
        var near = add("near", 1);
        var far = add("far", 5);
        assertEquals(List.of(near), space.getKNearestNeighbors("target", 1));
        original[0] = 6;
        assertEquals(List.of(far), space.getKNearestNeighbors("target", 1));
        near.getFullVector()[0] = 6;
        assertEquals(List.of(near), space.getKNearestNeighbors("target", 1));
    }

    @Test
    void changedCandidateIdentifierUpdatesCaseInsensitiveExclusion() {
        add("target", 0);
        class RenamedWord extends WordEntity {
            String identifier = "near";
            RenamedWord() { super("near", new double[]{1}, null); }
            @Override
            public String getIdentifier() { return identifier; }
        }
        var near = new RenamedWord();
        space.addEntity(near);
        var far = add("far", 5);
        assertEquals(List.of(near), space.getKNearestNeighbors("target", 1));
        near.identifier = "TARGET";
        assertEquals(List.of(far), space.getKNearestNeighbors("target", 1));
    }

    @Test
    void customMutableMetricDoesNotReuseAnEarlierRanking() {
        class MutableDistance extends EuclideanDistance {
            int direction = 1;
            @Override
            public double calculateDistance(double[] a, double[] b) {
                return direction * super.calculateDistance(a, b);
            }
        }
        var metric = new MutableDistance();
        space.setStrategy(metric);
        add("target", 1);
        var near = add("near", 2);
        var far = add("far", 5);
        assertEquals(List.of(near), space.getKNearestNeighbors("target", 1));
        metric.direction = -1;
        assertEquals(List.of(far), space.getKNearestNeighbors("target", 1));
    }
}
