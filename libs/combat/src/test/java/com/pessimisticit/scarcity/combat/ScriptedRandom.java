package com.pessimisticit.scarcity.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/** A generator that returns scripted uniforms and gaussians, and fails when one runs out; ids ({@code nextLong}) come from a fixed seed. */
final class ScriptedRandom implements RandomGenerator {

    private final Deque<Double> uniforms;
    private final Deque<Double> normals;
    private final SplittableRandom ids = new SplittableRandom(1);

    ScriptedRandom() {
        this.uniforms = new ArrayDeque<>();
        this.normals = new ArrayDeque<>();
    }

    ScriptedRandom uniform(double... us) {
        for (double u : us) {
            uniforms.add(u);
        }
        return this;
    }

    ScriptedRandom normal(double... zs) {
        for (double z : zs) {
            normals.add(z);
        }
        return this;
    }

    @Override
    public double nextDouble() {
        return next(uniforms, "uniform");
    }

    @Override
    public double nextGaussian() {
        return next(normals, "gaussian");
    }

    @Override
    public long nextLong() {
        return ids.nextLong();
    }

    private static double next(Deque<Double> queue, String what) {
        if (queue.isEmpty()) {
            throw new AssertionError("no scripted " + what + " left");
        }
        return queue.removeFirst();
    }
}
