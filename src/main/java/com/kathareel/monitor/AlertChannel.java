package com.kathareel.monitor;

/** One way to reach a person. A phone call service would be one more of these. */
@FunctionalInterface
public interface AlertChannel {

    void send(Alert alert);
}
