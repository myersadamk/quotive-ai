package io.github.myersadamk.quotive.data.repository;

import com.pgvector.PGvector;
import io.github.myersadamk.quotive.domain.quote.model.QuoteEmbedding;
import java.util.List;

/**
 * Utility class for pgvector type conversions between Java collections and PostgreSQL vector types.
 *
 * <h2>pgvector Integration</h2>
 * <p>Provides bidirectional conversion between Java collections and PostgreSQL vector types:
 * <pre>
 * Database (pgvector)  &lt;-&gt;  Java Application
 *     vector(1024)     &lt;-&gt;  List of Float
 *         |                     |
 *    PGvector obj      &lt;-&gt;  float[]
 * </pre>
 *
 * <h2>Why These Conversions?</h2>
 * <ul>
 *   <li>PGvector: pgvector driver's native representation (uses float[])</li>
 *   <li>float[]: Efficient low-level array for pgvector library</li>
 *   <li>List of Float: Immutable, type-safe collections for domain objects</li>
 * </ul>
 *
 * <h2>Mathematical Preservation</h2>
 * <p>Conversions preserve vector properties required for cosine similarity:
 * <pre>
 * Given embedding: [0.23, -0.15, 0.42, ...]
 *
 * 1. Store:    List &lt;Float&gt; -&gt; float[] -&gt; PGvector -&gt; PostgreSQL
 * 2. Retrieve: PostgreSQL -&gt; PGvector -&gt; float[] -&gt; List &lt;Float&gt;
 * 3. Verify:   Original approx equals Retrieved (within float precision ~1e-7)
 * </pre>
 *
 * <h2>Precision: float vs double</h2>
 * <p>Using float (32-bit) instead of double (64-bit) because:
 * <ul>
 *   <li>Embedding models output float32</li>
 *   <li>50% memory savings (1024 floats = 4KB vs 8KB)</li>
 *   <li>Precision sufficient for semantic similarity (7 significant digits)</li>
 *   <li>pgvector optimized for float32</li>
 * </ul>
 *
 * @see QuoteEmbedding
 * @see com.pgvector.PGvector
 */
final class TypeConversionFunctions {
    private TypeConversionFunctions() {}

    /**
     * Converts pgvector's native float[] to immutable Java List.
     *
     * <p>Called when READING embeddings from database.
     *
     * <h3>Conversion Flow</h3>
     * <pre>
     * PostgreSQL vector(1024)
     *   -&gt; jOOQ retrieval
     * PGvector object
     *   -&gt; toArray()
     * float[] = [0.23f, -0.15f, 0.42f, ...]
     *   -&gt; this method
     * List of Float = [0.23, -0.15, 0.42, ...]
     * </pre>
     *
     * <h3>Why Box to List?</h3>
     * <ul>
     *   <li>Immutability: List.of() creates unmodifiable list (thread-safe)</li>
     *   <li>Type safety: generic types work with record builders</li>
     *   <li>API consistency: QuoteEmbedding entity uses List of Float</li>
     * </ul>
     *
     * <h3>Mathematical Properties</h3>
     * <p>Preserves all vector operations:
     * <pre>
     * Given float[] arr = [a1, a2, ..., a1024]
     * Returns List = [a1, a2, ..., a1024]
     *
     * For all i: list.get(i) == arr[i] (within float precision)
     * Magnitude preserved: ||list|| == ||arr||
     * </pre>
     *
     * @param floats primitive float array from pgvector (typically 1024 elements)
     * @return immutable List of boxed Floats, or empty list if null
     * @see PGvector#toArray()
     * @see #toFloatArray(List) for reverse conversion
     */
    static List<Float> toFloatList(float[] floats) {
        if (floats == null) return List.of();
        Float[] boxed = new Float[floats.length];
        for (int i = 0; i < floats.length; i++) {
            boxed[i] = floats[i];
        }
        return List.of(boxed);
    }

    /**
     * Converts Java List to primitive float[] for pgvector storage.
     *
     * <p>Called when WRITING embeddings to database.
     *
     * <h3>Conversion Flow</h3>
     * <pre>
     * List of Float = [0.23, -0.15, 0.42, ...]
     *   -&gt; this method
     * float[] = [0.23f, -0.15f, 0.42f, ...]
     *   -&gt; new PGvector()
     * PGvector object
     *   -&gt; jOOQ parameter binding
     * PostgreSQL vector(1024)
     * </pre>
     *
     * <h3>Why Unbox to float[]?</h3>
     * <ul>
     *   <li>PGvector API: constructor requires float[] primitive array</li>
     *   <li>Memory efficiency: database stores as packed float32 array</li>
     *   <li>Protocol: binary format expects primitive types</li>
     * </ul>
     *
     * <h3>Mathematical Properties</h3>
     * <p>Maintains all vector operations needed for semantic search:
     * <pre>
     * Given List of Float = [v1, v2, ..., v1024]
     * Returns float[] arr = [v1, v2, ..., v1024]
     *
     * Properties preserved:
     *   1. Magnitude: sqrt(sum(vi^2)) is identical
     *   2. Direction: angle in 1024-D space unchanged
     *   3. Dot products: (arr · x) == (list · x)
     *   4. Cosine distance: 1 - (arr·x)/(||arr|| x ||x||) preserved
     * </pre>
     *
     * <h3>Null Handling</h3>
     * <pre>
     * Input: null or empty list -&gt; Output: float[0] (empty array)
     * </pre>
     *
     * <h3>Usage</h3>
     * <pre>
     * List of Float embedding = quoteEmbedding.getEmbedding();  // 1024 floats
     * float[] arr = Mappers.toFloatArray(embedding);
     * PGvector pgVec = new PGvector(arr);
     * // jOOQ handles parameter binding
     * </pre>
     *
     * @param list immutable List of Floats from domain model (typically 1024 elements)
     * @return primitive float array suitable for PGvector constructor
     * @see PGvector#PGvector(float[])
     * @see #toFloatList(float[]) for reverse conversion
     */
    public static float[] toFloatArray(List<Float> list) {
        if (list == null || list.isEmpty()) return new float[0];
        float[] arr = new float[list.size()];
        for (int i = 0; i < list.size(); i++) {
            arr[i] = list.get(i);
        }
        return arr;
    }
}
