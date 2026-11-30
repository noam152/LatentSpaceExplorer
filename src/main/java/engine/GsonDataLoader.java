package engine;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import model.ILatentEntity;
import model.WordEntity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads a complete pair of UTF-8 embedding tables, preserving full-vector row order. */
public class GsonDataLoader implements IDataLoader {
    static final String FULL_FILE = "full_vectors.json";
    static final String PCA_FILE = "pca_vectors.json";

    private static class JsonWord {
        String word;
        double[] vector;
    }

    private final TypeAdapter<JsonWord[]> rows = new Gson().getAdapter(JsonWord[].class);

    @Override
    public List<ILatentEntity> loadEntities(String pathFull, String pathPCA) throws IOException {
        return loadPair(Path.of(pathFull).toUri().toURL(), Path.of(pathPCA).toUri().toURL());
    }

    List<ILatentEntity> loadResources(String fullResource, String pcaName) throws IOException {
        URL full = GsonDataLoader.class.getResource(fullResource);
        if (full == null) throw new IOException("Missing classpath resource: " + fullResource);
        // Resolve its sibling in the same directory or JAR, even when the classpath has multiple entries.
        return loadPair(full, new URL(full, pcaName));
    }

    private List<ILatentEntity> loadPair(URL fullSource, URL pcaSource) throws IOException {
        Map<String, double[]> full = readVectors(fullSource);
        Map<String, double[]> pca = readVectors(pcaSource);
        List<ILatentEntity> entities = new ArrayList<>(full.size());
        for (var entry : full.entrySet()) {
            String word = entry.getKey();
            double[] projection = pca.remove(word);
            if (projection == null) throw new IOException("Missing PCA vector for '" + word + "' in " + pcaSource);
            if (projection.length > entry.getValue().length) {
                throw new IOException("PCA dimension exceeds full-vector dimension for '" + word + "' in " + pcaSource);
            }
            entities.add(new WordEntity(word, entry.getValue(), projection));
        }
        if (!pca.isEmpty()) {
            throw new IOException("Missing full vector for '" + pca.keySet().iterator().next() + "' in " + fullSource);
        }
        return entities;
    }

    private Map<String, double[]> readVectors(URL source) throws IOException {
        JsonWord[] parsed;
        try (var reader = new JsonReader(new BufferedReader(new InputStreamReader(source.openStream(), StandardCharsets.UTF_8)))) {
            parsed = rows.read(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Unexpected trailing JSON");
        } catch (IOException | JsonParseException | IllegalStateException | IllegalArgumentException ex) {
            throw new IOException("Cannot read embedding data at " + source + ": " + ex.getMessage(), ex);
        }
        if (parsed == null || parsed.length == 0) throw new IOException("Empty embedding table at " + source);

        Map<String, double[]> vectors = new LinkedHashMap<>();
        Set<String> identifiers = new HashSet<>();
        int dimension = 0;
        for (JsonWord row : parsed) {
            if (row == null || row.word == null || row.word.isBlank()) {
                throw new IOException("Missing word identifier in " + source);
            }
            // SpaceManager indexes identifiers case-insensitively.
            if (!identifiers.add(row.word.toLowerCase())) {
                throw new IOException("Duplicate word identifier '" + row.word + "' in " + source);
            }
            if (row.vector == null || row.vector.length == 0 || (dimension != 0 && row.vector.length != dimension)) {
                throw new IOException("Invalid vector dimension for '" + row.word + "' in " + source);
            }
            for (double value : row.vector) {
                if (!Double.isFinite(value)) throw new IOException("Non-finite vector value for '" + row.word + "' in " + source);
            }
            dimension = row.vector.length;
            vectors.put(row.word, row.vector);
        }
        return vectors;
    }
}
