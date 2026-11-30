package gui;

import engine.SpaceManager;
import math.EuclideanDistance;
import model.WordEntity;
import org.junit.jupiter.api.Test;
import state.State2D;
import state.State3D;

import javax.swing.SwingUtilities;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NeighborViewReuseTest {
    @Test
    void sidebarQueriesAndRealPaintsReuseTheSelectionAcrossViewChanges() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var space = new SpaceManager();
            class CountingMetric extends EuclideanDistance {
                int calls;
                @Override
                public boolean supportsResultCaching() { return true; }
                @Override
                public double calculateDistance(double[] a, double[] b) {
                    calls++;
                    return super.calculateDistance(a, b);
                }
            }
            var metric = new CountingMetric();
            space.setStrategy(metric);
            for (int i = 0; i < 4; i++) {
                space.addEntity(new WordEntity("word" + i, new double[]{i}, new double[]{i, 0, 0}));
            }
            var view = new LatentSpaceView(space);
            view.setSize(200, 200);
            // Model the sidebar's two query paths without constructing a top-level window.
            view.setOnWordSelected(word -> space.getKNearestNeighbors(word, space.getKNeighbors()));
            space.addObserver(() -> space.getKNearestNeighbors(view.getSelectedWord(), space.getKNeighbors()));
            view.searchAndSelectWord("word0");
            var image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            try {
                view.paint(graphics);
                space.setProjectionState(new State3D());
                space.setRotationX(0.5);
                space.setRotationY(1);
                space.setDisplayAxes(1, 2, 0);
                view.paint(graphics);
                view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0, 0, 5, 5, 1, false));
                view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_DRAGGED, 0, 0, 20, 30, 0, false));
                view.dispatchEvent(new MouseWheelEvent(view, MouseEvent.MOUSE_WHEEL, 0, 0, 20, 30, 0, false,
                        MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1));
                view.setSize(400, 400);
                view.paint(graphics);
                space.setProjectionState(new State2D());
                view.paint(graphics);
                assertEquals(3, metric.calls);
                view.searchAndSelectWord("word1");
                view.paint(graphics);
                assertEquals(6, metric.calls);
            } finally {
                graphics.dispose();
            }
        });
    }
}
