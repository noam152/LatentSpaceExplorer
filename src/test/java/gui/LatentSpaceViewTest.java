package gui;

import engine.SpaceManager;
import math.CosineDistance;
import model.WordEntity;
import org.junit.jupiter.api.Test;
import state.State2D;
import state.State3D;

import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LatentSpaceViewTest {
    private static SpaceManager singlePoint() {
        var space = new SpaceManager();
        space.addEntity(new WordEntity("point", new double[]{1, 2, 3}, new double[]{0, 1, 2}));
        return space;
    }

    @Test
    void repeatedResizesKeepDrawingAndSelectionAlignedIn2D() throws Exception {
        SwingUtilities.invokeAndWait(() -> checkResizes(singlePoint(), 0.5));
    }

    @Test
    void repeatedResizesKeepDrawingAndSelectionAlignedInRotated3D() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var space = singlePoint();
            space.setProjectionState(new State3D());
            space.setRotationY(Math.PI / 2);
            checkResizes(space, 0.75);
        });
    }

    private void checkResizes(SpaceManager space, double xFraction) {
        var view = new LatentSpaceView(space);
        var selections = new ArrayList<String>();
        view.setOnUserClickRequest(word -> {
            selections.add(word);
            view.searchAndSelectWord(word);
        });
        Point previous = null;
        for (Point size : List.of(new Point(160, 160), new Point(320, 160),
                new Point(320, 320), new Point(256, 256))) {
            view.setSize(size.x, size.y);
            var current = new Point((int) (size.x * xFraction), size.y * 3 / 8);
            // A mouse event can arrive before the first paint at the new size.
            if (previous != null) click(view, previous);
            assertTrue(selections.isEmpty());
            click(view, current);
            assertEquals(List.of("point"), selections);
            assertEquals("point", view.getSelectedWord());
            view.searchAndSelectWord("");
            selections.clear();

            var image = paint(view);
            int background = view.getBackground().getRGB();
            assertNotEquals(background, image.getRGB(current.x, current.y));
            if (previous != null) assertEquals(background, image.getRGB(previous.x, previous.y));
            previous = current;
        }
    }

    @Test
    void onlyGeometryChangesReprojectTheCachedDrawing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            class CountingProjection extends State2D {
                int calls;
                @Override
                public double[] transform(double[] vector, SpaceManager space) {
                    calls++;
                    return super.transform(vector, space);
                }
            }
            var space = singlePoint();
            var projection = new CountingProjection();
            space.setProjectionState(projection);
            var view = new LatentSpaceView(space);
            view.setSize(160, 160);
            paint(view);
            space.setStrategy(new CosineDistance());
            space.setKNeighbors(2);
            paint(view);
            assertEquals(1, projection.calls);
            space.setDisplayAxes(2, 0, 1);
            var image = paint(view);
            assertEquals(2, projection.calls);
            assertNotEquals(view.getBackground().getRGB(), image.getRGB(120, 80));
        });
    }

    private void click(LatentSpaceView view, Point point) {
        view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_CLICKED, 0, 0, point.x, point.y, 1, false));
    }

    @Test
    void panAndZoomKeepTheirOffsetsAfterResize() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var view = new LatentSpaceView(singlePoint());
            view.setSize(160, 160);
            paint(view);
            view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0, 0, 10, 10, 1, false));
            view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_DRAGGED, 0, 0, 30, 40, 0, false));
            view.dispatchEvent(new MouseWheelEvent(view, MouseEvent.MOUSE_WHEEL, 0, 0, 30, 40, 0, false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1));
            view.setSize(320, 320);
            // Default zoom 4 becomes 4.4; pan adds (20, 30) screen pixels.
            Point expected = new Point(180, 153);
            var image = paint(view);
            assertNotEquals(view.getBackground().getRGB(), image.getRGB(expected.x, expected.y));
            view.setOnUserClickRequest(view::searchAndSelectWord);
            click(view, expected);
            assertEquals("point", view.getSelectedWord());
        });
    }

    private BufferedImage paint(LatentSpaceView view) {
        var image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            view.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
