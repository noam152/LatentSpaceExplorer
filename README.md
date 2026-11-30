# LatentSpaceExplorer

[![Verify](https://github.com/noam152/LatentSpaceExplorer/actions/workflows/verify.yml/badge.svg?branch=master)](https://github.com/noam152/LatentSpaceExplorer/actions/workflows/verify.yml?query=branch%3Amaster)

LatentSpaceExplorer is an interactive Java desktop application for exploring pretrained GloVe word embeddings through 2D and 3D visualization, semantic similarity, and vector arithmetic.

The application combines 100-dimensional word embeddings, PCA-based dimensionality reduction, and an interactive Swing interface to explore semantic relationships across a vocabulary of 5,000 words.

Semantic calculations operate on the original embedding vectors, independently of the visualization. Rotating the word cloud changes its appearance, while switching the distance metric can change the nearest-neighbor results.

![Two-dimensional word cloud with king selected and its nearest neighbors highlighted](docs/images/king-neighbors-2d.png)

*Selecting a word connects it to its semantic neighbors on the PCA plot.*

## Key features

- Explore 5,000 words in a 2D scatter plot or a rotatable 3D view. Select PCA axes, drag to pan, scroll to zoom, or auto-center a search result.
- Highlight and list up to 50 nearest neighbors using Euclidean or cosine distance, or measure the distance between two words directly.
- Solve word analogies, find the closest word to a group centroid, and rank vocabulary words along an axis defined by two anchors.
- Undo word selections, axis assignments, and metric changes. Start with the bundled data or supply a matching pair of external embedding files.

## Quick start

To build from source, install a JDK supporting Java 17 and Maven. JDK 17 and Maven 3.9.9 were used for verification. From a terminal:

```sh
git clone https://github.com/noam152/LatentSpaceExplorer.git
cd LatentSpaceExplorer
mvn verify
java -jar target/LatentSpaceExplorer-1.0-SNAPSHOT-jar-with-dependencies.jar
```

`mvn verify` compiles the project, runs the unit tests, builds both JARs, and checks the packaged resources. Maven may download dependencies on the first build. If you already have the JAR with dependencies, run the last command with its actual path from any directory. A Java 17+ runtime with a graphical desktop is sufficient. Ordinary startup uses bundled data and requires no Python, model download, or network connection.

## Try it with the bundled vocabulary

| Operation | Input | Result |
|---|---|---|
| Compare neighbors | Search for `king` with K=5 | Euclidean gives `prince, queen, brother, son, kingdom`. Switch to cosine and `son` moves ahead of `brother`. |
| Solve an analogy | Enter `king - man + woman` in the Word Arithmetic Lab | The closest eligible word to the resulting vector is `queen`. The three input words are excluded. |
| Find a representative word | Enter `apple, orange` in Cluster Centroid with Euclidean distance | The closest eligible word to the mean vector is `green`. The inputs are excluded from the candidates. |
| Explore a semantic axis | Project `good` versus `bad` with Top K Words set to 3 | The `good` end includes `excellent`, `cooperation`, and `peace`. The `bad` end includes `losses`, `scandal`, and `caused`. |

![Word Arithmetic Lab displaying king minus man plus woman with queen as the result](docs/images/word-analogy.png)

*The lab finds the vocabulary word closest to the calculated analogy vector.*

## Embeddings and visualization

The Python preparation script takes the first 5,000 entries from Gensim’s `glove-wiki-gigaword-100` vocabulary and fits a 50-component principal component analysis (PCA) to their 100-dimensional GloVe vectors. Each word has both representations. [Preparation script](embedder.py)

**Semantic calculations** use the original 100 coordinates. Euclidean distance measures straight-line separation. Cosine distance is one minus cosine similarity. For a semantic axis from word A to word B, the engine scores each other word by its dot product with `B − A` and displays the two ends of the ranking. [Semantic engine](src/main/java/engine/SpaceManager.java)

**Display coordinates** come from the PCA representation. The axis controls expose component indices 0 through 10. The 2D view draws the two selected components. The 3D view uses three components, applies yaw and pitch, and uses depth to order and size the points. A word that looks close on screen can still be far away in the original space. [Projection implementations](src/main/java/state)

![Rotated three-dimensional PCA view of the word cloud with king selected](docs/images/king-neighbors-3d.png)

*Yaw and pitch reveal the same neighborhood from another angle.*

## Architecture and technologies

| Responsibility | Implementation |
|---|---|
| Startup and data loading | `engine.Main` initializes `LatentSpaceEngine` and opens the Swing window on the event dispatch thread. `GsonDataLoader` reads UTF-8 JSON, validates the two tables, and joins them by word identifier. |
| Analysis | `SpaceManager` owns the vocabulary and computes neighbors, analogies, centroids, and axis projections. Euclidean and cosine distance implement the same Strategy interface, so the UI can switch metrics at runtime. |
| Interaction and rendering | `MainWindow` connects controls to the engine. `LatentSpaceView` uses Java2D to draw the cloud and uses the same screen projection for hit testing. Model notifications refresh the view and sidebar. |
| Undo | Selection, axis, and metric changes are Command objects. Each captures the prior state, and `CommandManager` keeps the history used by the Undo button. |
| Data preparation | Python, Gensim, NumPy, and scikit-learn prepare the JSON files offline. The desktop application runs on Java and uses Gson to load them. |

### Nearest-neighbor performance

On a cache miss, the engine computes one distance per eligible candidate and compares those stored scores in a min-heap. The sidebar and renderer share the most recent query result. Changing the word, K, metric, or vocabulary can require a new search. The cache also checks identifiers and full vectors for in-place edits. Pan, zoom, rotation, and PCA-axis changes can reuse the result.

| Query workload | Before | After | Speedup |
| --- | --- | --- | --- |
| Uncached queries | 0.998 ms | 0.730 ms | 1.37x |
| Repeated cached query | 0.993 ms | 0.201 ms | 4.94x |

Both workloads used Euclidean distance and K=5. The first cycled among three words. The second repeated `king` and made zero new distance calculations on cache hits. Speedups use the displayed median times. Measurements used the bundled dataset on one Windows machine with JDK 25, three fresh JVMs per revision, and seven timed batches after warm-up. They measure query time only. [Benchmark harness](benchmarks/NeighborBench.java)

### Resource packaging

Maven packages one canonical pair of embedding files from `src/main/resources`. The loader opens both resources directly from the classpath, including inside a JAR. Removing the former root copies reduced the current tracked dataset footprint from 32,016,108 to **16,008,054 bytes**. Historical commits still contain the earlier tree.

## Tests and continuous integration

On Windows, `mvn verify` passed **45 headless unit tests and 2 packaged integration checks** using Temurin 17.0.21.1. Coverage includes distance and ranking behavior, cache invalidation, selection after canvas resizing, and invalid datasets. The integration checks compare packaged bytes with the canonical resources and initialize the assembled application from an empty external directory. [Test suite](src/test/java) · [Packaged checks](src/test/java/engine/PackagedDatasetIT.java)

GitHub Actions runs Maven verification on Ubuntu and Windows for pushes and pull requests targeting `master`. In the verified run, `mvn verify` passed all 45 unit tests and both packaged integration checks on each platform using Temurin Java 17. [Verified run](https://github.com/noam152/LatentSpaceExplorer/actions/runs/46423228050) · [CI workflow](.github/workflows/verify.yml)

## Optional dataset regeneration

Use the bundled files for normal exploration. To regenerate an **external** pair, choose a Python 3 environment (verified with Python 3.12), then run these commands from the repository root:

```sh
python -m pip install -r requirements.txt
python embedder.py
```

The script writes or overwrites `full_vectors.json` and `pca_vectors.json` in the current directory. To keep the output elsewhere, run the script by its path from the desired output directory. Gensim may download the pretrained model on the first run. [Python dependencies](requirements.txt)

To regenerate and then launch the GUI in one step, run from the directory containing `embedder.py`. From the repository root after building:

```sh
java -jar target/LatentSpaceExplorer-1.0-SNAPSHOT-jar-with-dependencies.jar --regenerate-data
```

The Java launcher defaults to `py -3` on Windows and `python3` elsewhere. Set `LATENTSPACE_PYTHON` to the Python executable with the dependencies installed to select a specific environment.

**Dataset precedence:** If neither JSON file exists in the launch directory, the application loads the bundle. If either exists, both must be present and valid. Each table needs unique, nonblank word identifiers and finite vectors of consistent, positive length. The identifier sets must match, and PCA vectors cannot be longer than the full vectors. A partial or invalid external pair stops startup with a diagnostic.

## Project structure

```text
src/main/java/       engine, model, math, state, history, and Swing UI
src/main/resources/  canonical embedding JSON and dependency license text
src/test/            unit tests, packaged checks, and small data fixtures
benchmarks/          standalone nearest-neighbor benchmark
docs/images/         application screenshots
.github/workflows/   Java 17 verification workflow
embedder.py          GloVe extraction and PCA preparation
requirements.txt     optional Python dependencies
pom.xml              Maven build, tests, and JAR assembly
```

## Attribution and licensing

The pretrained vectors are from Jeffrey Pennington, Richard Socher, and Christopher D. Manning’s GloVe project, distributed through Gensim. The bundled PCA coordinates derive from those vectors. Dataset provenance, upstream terms, and dependency licenses are documented in [Third-party materials](THIRD_PARTY.md).
