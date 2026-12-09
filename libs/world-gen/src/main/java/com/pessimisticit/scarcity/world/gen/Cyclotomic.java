package com.pessimisticit.scarcity.world.gen;

/**
 * An exact point of the plane that is a whole-number sum of unit steps at multiples of 30 degrees:
 * {@code a + b ω + c ω² + d ω³} for {@code ω = e^(iπ/6)}, with {@code ω⁴ = ω² - 1}. Turning by 30
 * degrees, mirroring in the x axis and adding are all exact on four integers, so two tiles that meet
 * at a corner hold equal keys however they were reached, and {@link #x} and {@link #y} are computed
 * from the key alone ({@link FractalLattice}).
 */
record Cyclotomic(int a, int b, int c, int d) {

    private static final double ROOT3 = Math.sqrt(3.0);

    /** The unit steps {@code ω^k}, {@code k} in 0..11: the directions of every edge, counter-clockwise from +x. */
    private static final Cyclotomic[] STEPS = steps();

    private static Cyclotomic[] steps() {
        Cyclotomic[] steps = new Cyclotomic[12];
        steps[0] = new Cyclotomic(1, 0, 0, 0);
        for (int k = 1; k < 12; k++) {
            steps[k] = steps[k - 1].turn();
        }
        return steps;
    }

    /** The unit step at {@code k} times 30 degrees. */
    static Cyclotomic step(int k) {
        return STEPS[Math.floorMod(k, 12)];
    }

    Cyclotomic plus(Cyclotomic other) {
        return new Cyclotomic(a + other.a, b + other.b, c + other.c, d + other.d);
    }

    Cyclotomic times(int multiplier) {
        return new Cyclotomic(a * multiplier, b * multiplier, c * multiplier, d * multiplier);
    }

    /** Turned 30 degrees counter-clockwise about (0, 0): times ω. */
    Cyclotomic turn() {
        return new Cyclotomic(-d, a, b + d, c);
    }

    /** Turned {@code steps} times 30 degrees. */
    Cyclotomic turn(int steps) {
        Cyclotomic turned = this;
        for (int i = 0; i < steps; i++) {
            turned = turned.turn();
        }
        return turned;
    }

    /** Reflected in the x axis: the complex conjugate. */
    Cyclotomic mirror() {
        return new Cyclotomic(a + c, b, -c, -b - d);
    }

    double x() {
        return a + b * ROOT3 / 2 + c / 2.0;
    }

    double y() {
        return b / 2.0 + c * ROOT3 / 2 + d;
    }
}
