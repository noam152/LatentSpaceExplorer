package math;

/**
 * The "Contract" for all measurement tools.
 */
public interface IDistanceStrategy {

    /** Opt in only when distances for fixed vectors remain stable between calls to setStrategy. */
    default boolean supportsResultCaching() {
        return false;
    }

    /**
     * Calculates the distance between two N-dimensional vectors.
     */
    double calculateDistance(double[] vector1, double[] vector2);
}
