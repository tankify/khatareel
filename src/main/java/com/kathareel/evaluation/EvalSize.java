package com.kathareel.evaluation;

/** A quick look while working on a prompt, or everything before a prompt goes into use. */
public enum EvalSize {
    QUICK(3),
    FULL(Integer.MAX_VALUE);

    private final int maxIdeas;

    EvalSize(int maxIdeas) {
        this.maxIdeas = maxIdeas;
    }

    int maxIdeas() {
        return maxIdeas;
    }

    String kind() {
        return "EVALS_" + name();
    }
}
