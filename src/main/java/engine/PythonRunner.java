package engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/**
 * Take care of the execution of external Python scripts.
 * The bridge between the Java engine and the Python data.
 */
public class PythonRunner {

    /**
     * A custom alarm for when Python misbehaves.
     */
    public static class PythonExecutionException extends Exception {
        public PythonExecutionException(String message) {
            super(message);
        }
    }

    /**
     * Helper method to determine the correct Python command based on the OS.
     * An explicit interpreter may point into a virtual environment.
     */
    private String[] getPythonCommand() {
        String interpreter = System.getenv("LATENTSPACE_PYTHON");
        if (interpreter != null && !interpreter.isBlank()) {
            return new String[]{interpreter};
        }
        String os = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);

        if (os.startsWith("windows")) {
            // Windows specific launcher
            return new String[]{"py", "-3"};
        } else {
            // Linux and macOS standard command
            return new String[]{"python3"};
        }
    }

    /**
     * Starts the Python script and waits for it to finish successfully.
     */
    public void runEmbedderScript() throws PythonExecutionException {
        try {
            // Resolve the interpreter only for explicit regeneration.
            String[] baseCmd = getPythonCommand();

            // 2. Build the full command array dynamically: base command + script name
            String[] fullCmd = new String[baseCmd.length + 1];
            System.arraycopy(baseCmd, 0, fullCmd, 0, baseCmd.length);
            fullCmd[fullCmd.length - 1] = "embedder.py";

            // 3. Pass the dynamic command to the ProcessBuilder
            ProcessBuilder pb = new ProcessBuilder(fullCmd);

            // Merge standard error (stderr) into standard output (stdout)
            pb.redirectErrorStream(true);

            // Launch the external Python process
            Process p = pb.start();

            // Prepare a bucket to catch everything Python prints out
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder output = new StringBuilder();
            String line;

            // Continuously read the stream until the Python script stops printing
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }

            // Suspend Java execution until Python finishes.
            int exitCode = p.waitFor();

            if (exitCode != 0) {
                throw new PythonExecutionException("Python script failed with exit code " + exitCode + ".\nOutput:\n" + output.toString());
            }

        } catch (IOException | InterruptedException e) {
            // Handle InterruptedException correctly by restoring the interrupted status
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new PythonExecutionException("Failed to execute python process: " + e.getMessage());
        }
    }
}
