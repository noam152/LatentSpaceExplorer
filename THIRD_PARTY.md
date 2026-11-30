# Third-party materials

## Embeddings

The bundled full-vector file contains the first 5,000 words from Gensim's `glove-wiki-gigaword-100` distribution of Stanford's GloVe vectors, trained on Wikipedia 2014 and Gigaword 5. The PCA file contains 50-component projections of those 100-dimensional vectors. Credit Jeffrey Pennington, Richard Socher and Christopher D. Manning, *GloVe: Global Vectors for Word Representation* (2014). [Paper](https://aclanthology.org/D14-1162/) · [Stanford project](https://nlp.stanford.edu/projects/glove/)

Stanford lists its pretrained vectors, including the Wikipedia 2014 + Gigaword 5 release, under the Open Data Commons Public Domain Dedication and License 1.0. Gensim's catalog identifies the same data license. It permits copying, adapting, and distributing the data. The citation above records the source of both JSON files. Stanford licenses the GloVe training software separately under Apache 2.0. [Stanford download and licensing information](https://nlp.stanford.edu/projects/glove/) · [Gensim model metadata](https://github.com/piskvorky/gensim-data/blob/master/list.json) · [PDDL text](https://opendatacommons.org/licenses/pddl/1-0/)

## Software

The JAR with dependencies includes Google Gson 2.10.1 under Apache License 2.0. Its license text is packaged at `META-INF/licenses/Gson-LICENSE.txt`. Retain the license and applicable attribution notices when redistributing Gson. JUnit Jupiter 5.10.0 is a test dependency under Eclipse Public License 2.0. [Gson license](https://github.com/google/gson/blob/gson-parent-2.10.1/LICENSE) · [JUnit license](https://github.com/junit-team/junit5/blob/r5.10.0/LICENSE.md)

Gensim, NumPy, and scikit-learn are separately installed Python dependencies for regeneration. This attribution document grants no license to the project's original source code.
