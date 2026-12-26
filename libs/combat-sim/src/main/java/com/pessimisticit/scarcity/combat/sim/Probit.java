package com.pessimisticit.scarcity.combat.sim;

/**
 * Whether a measured win rate is on its target, judged on the normal scale: both go through Φ⁻¹, the inverse of the
 * standard normal's distribution function, and must be within {@link #TOLERANCE}. So a cell near 50% has room (±10
 * points) and one near 0% or 100% has little (2% allows about 1% to 3.6%).
 */
final class Probit {

    /** The largest |Φ⁻¹(measured) − Φ⁻¹(target)| that is on target. */
    static final double TOLERANCE = 0.25;
    /** Targets of 0% or 100% are judged as this close to them: Φ⁻¹ of 0 or 1 is infinite. */
    private static final double EDGE = 0.001;

    /** Φ⁻¹ by Acklam's rational approximation: absolute error under 1e-4, plenty against a tolerance of 0.25. */
    static final Probit ACKLAM = new Probit(
            new double[] {-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02,
                1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00},
            new double[] {-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02,
                6.680131188771972e+01, -1.328068155288572e+01},
            new double[] {-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00,
                -2.549671010115649e+00, 4.374664141464968e+00, 2.938163982698783e+00},
            new double[] {7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00,
                3.754408661907416e+00},
            0.02425);

    /** The fraction's coefficients in the middle of (0, 1). */
    private final double[] centralTop;
    private final double[] centralBottom;
    /** The fraction's coefficients in the two tails. */
    private final double[] tailTop;
    private final double[] tailBottom;
    /** The probability below which, and above one less which, a tail begins. */
    private final double low;

    private Probit(double[] centralTop, double[] centralBottom, double[] tailTop, double[] tailBottom, double low) {
        this.centralTop = centralTop;
        this.centralBottom = centralBottom;
        this.tailTop = tailTop;
        this.tailBottom = tailBottom;
        this.low = low;
    }

    /**
     * Whether {@code wins} of {@code fights} is on {@code target}. The measured rate is {@code (wins + ½) / (fights +
     * 1)}, so no wins or no losses still has a finite Φ⁻¹.
     */
    boolean onTarget(int wins, int fights, double target) {
        double measured = (wins + 0.5) / (fights + 1.0);
        double aimed = Math.clamp(target, EDGE, 1 - EDGE);
        return Math.abs(inverse(measured) - inverse(aimed)) <= TOLERANCE;
    }

    /** Φ⁻¹(probability) for 0 &lt; probability &lt; 1. */
    double inverse(double probability) {
        if (probability < low) {
            return tail(Math.sqrt(-2 * Math.log(probability)));
        }
        if (probability > 1 - low) {
            return -tail(Math.sqrt(-2 * Math.log(1 - probability)));
        }
        double centred = probability - 0.5;
        double squared = centred * centred;
        return polynomial(centralTop, squared) * centred / (polynomial(centralBottom, squared) * squared + 1);
    }

    private double tail(double root) {
        return polynomial(tailTop, root) / (polynomial(tailBottom, root) * root + 1);
    }

    /** {@code coefficients[0]·x^(n−1) + … + coefficients[n−1]}, by Horner's rule. */
    private static double polynomial(double[] coefficients, double x) {
        double sum = 0;
        for (double coefficient : coefficients) {
            sum = sum * x + coefficient;
        }
        return sum;
    }
}
