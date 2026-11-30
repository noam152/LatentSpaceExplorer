package engine;

import gui.MainWindow;

import javax.swing.*; // Java's built-in GUI toolkit

/**
 * The entry point of the LatentSpace application.
 * Responsible for wakes up the engine and launching the (GUI) safely.
 */
public class Main {

    public static void main(String[] args) {

        LatentSpaceEngine engine = new LatentSpaceEngine(); // Create the core application engine

        try {
            if (args.length == 1 && "--regenerate-data".equals(args[0])) {
                new PythonRunner().runEmbedderScript();
            }
            engine.initialize();

            // Step 2: Launch the GUI on the Event Dispatch Thread (EDT) for thread safety
            SwingUtilities.invokeLater(() -> {
                MainWindow window = new MainWindow(engine);
                window.setVisible(true); // Displays the window
            });

        } catch (Exception e) {
            throw new IllegalStateException("Failed to start system: " + e.getMessage(), e);
        }
    }
}
