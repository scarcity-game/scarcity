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

    private static final double[] A = {-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02,
        1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00};
    private static final double[] B = {-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02,
        6.680131188771972e+01, -1.328068155288572e+01};
    private static final double[] C = {-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00,
        -2.549671010115649e+00, 4.374664141464968e+00, 2.938163982698783e+00};
    private static final double[] D = {7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00,
        3.754408661907416e+00};
    private static final double LOW = 0.02425;

    private Probit() {
    }

    /**
     * Whether {@code wins} of {@code fights} is on {@code target}. The measured rate is {@code (wins + ½) / (fights +
     * 1)}, so no wins or no losses still has a finite Φ⁻¹.
     */
    static boolean onTarget(int wins, int fights, double target) {
        double measured = (wins + 0.5) / (fights + 1.0);
        double aimed = Math.clamp(target, EDGE, 1 - EDGE);
        return Math.abs(inverse(measured) - inverse(aimed)) <= TOLERANCE;
    }

    /**
     * Φ⁻¹(probability) for 0 &lt; probability &lt; 1, by Acklam's rational approximation (absolute error under
     * 1e-4: plenty against a tolerance of 0.25).
     */
    static double inverse(double probability) {
        if (probability < LOW) {
            return tail(Math.sqrt(-2 * Math.log(probability)));
        }
        if (probability > 1 - LOW) {
            return -tail(Math.sqrt(-2 * Math.log(1 - probability)));
        }
        double centred = probability - 0.5;
        double squared = centred * centred;
        return polynomial(A, squared) * centred / (polynomial(B, squared) * squared + 1);
    }

    private static double tail(double root) {
        return polynomial(C, root) / (polynomial(D, root) * root + 1);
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
