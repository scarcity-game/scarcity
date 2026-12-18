package com.pessimisticit.scarcity.world.model.rules;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.random.RandomGenerator;

/** A generator that returns scripted uniforms and gaussians, and fails when one runs out. */
public final class ScriptedRandom implements RandomGenerator {

    private final Deque<Double> uniforms;
    private final Deque<Double> normals;

    public ScriptedRandom() {
        this.uniforms = new ArrayDeque<>();
        this.normals = new ArrayDeque<>();
    }

    public ScriptedRandom uniform(double... us) {
        for (double u : us) {
            uniforms.add(u);
        }
        return this;
    }

    public ScriptedRandom normal(double... zs) {
        for (double z : zs) {
            normals.add(z);
        }
        return this;
    }

    /** How many scripted values were not drawn: 0 when the code under test took every one. */
    public int left() {
        return uniforms.size() + normals.size();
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
        throw new AssertionError("nextLong is not scripted");
    }

    private static double next(Deque<Double> queue, String what) {
        if (queue.isEmpty()) {
            throw new AssertionError("no scripted " + what + " left");
        }
        return queue.removeFirst();
    }
}
