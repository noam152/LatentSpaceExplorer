package engine;

import history.CommandManager;
import model.ILatentEntity;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/** Loads the vocabulary and exposes the application's space and command managers. */
public class LatentSpaceEngine {
    private final SpaceManager spaceManager = new SpaceManager();
    private final CommandManager commandManager = new CommandManager();
    private final GsonDataLoader dataLoader = new GsonDataLoader();

    public void initialize() throws IOException {
        initialize(Path.of(""));
    }

    /** A local pair overrides the bundle. A partial override is a configuration error. */
    void initialize(Path directory) throws IOException {
        Path full = directory.resolve(GsonDataLoader.FULL_FILE);
        Path pca = directory.resolve(GsonDataLoader.PCA_FILE);
        List<ILatentEntity> data;
        if (Files.notExists(full, LinkOption.NOFOLLOW_LINKS) && Files.notExists(pca, LinkOption.NOFOLLOW_LINKS)) {
            data = dataLoader.loadResources("/" + GsonDataLoader.FULL_FILE, GsonDataLoader.PCA_FILE);
            System.out.println("Loaded bundled embedding data.");
        } else {
            if (!Files.isRegularFile(full) || !Files.isRegularFile(pca)) {
                throw new IOException("External embedding data requires both " + full.toAbsolutePath() + " and "
                        + pca.toAbsolutePath() + " as regular files.");
            }
            data = dataLoader.loadEntities(full.toString(), pca.toString());
            System.out.println("Loaded external embedding data from " + directory.toAbsolutePath());
        }
        // Replace the previous vocabulary only after the complete pair has passed validation.
        spaceManager.getAllEntities().clear();
        spaceManager.setEntities(data);
    }

    public SpaceManager getSpaceManager() {
        return spaceManager;
    }

    public CommandManager getCommandManager() {
        return commandManager;
    }
}
