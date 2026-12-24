package com.kathareel.evaluation;

/** One question about the quality of the agents, and its answer. */
public record EvalCheck(String name, boolean passed, String details) {
}
