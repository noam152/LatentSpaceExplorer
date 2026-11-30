package gui;

import engine.SpaceManager;
import model.WordEntity;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.Component;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class CentroidPanelTest {
    @Test
    void resultHeadingAndReturnedWordFitTheExistingPanel() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var space = new SpaceManager();
            space.addEntity(new WordEntity("sample", new double[]{1}, null));
            space.addEntity(new WordEntity("representative", new double[]{2}, null));
            JPanel panel = MainWindow.createCentroidPanel(space);
            component(panel, JTextField.class).setText("sample");
            component(panel, JButton.class).doClick(0);
            panel.setSize(panel.getMaximumSize());
            panel.doLayout();
            var labels = Arrays.stream(panel.getComponents()).filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast).toList();
            assertTrue(labels.stream().anyMatch(label -> label.getText().equals("Closest Word to Centroid")));
            assertTrue(labels.stream().anyMatch(label -> label.getText().equals("representative")));
            for (JLabel label : labels) {
                assertTrue(label.getWidth() >= label.getPreferredSize().width, label.getText());
                assertTrue(label.getHeight() >= label.getPreferredSize().height, label.getText());
                assertTrue(panel.getVisibleRect().contains(label.getBounds()), label.getText());
            }
        });
    }

    private <T extends Component> T component(JPanel panel, Class<T> type) {
        return Arrays.stream(panel.getComponents()).filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }
}
