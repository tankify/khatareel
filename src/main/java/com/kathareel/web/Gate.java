package com.kathareel.web;

import java.util.Optional;

/** Decides who may come in and what they may send. The server asks it before every request. */
public interface Gate {

    /** Finds the signed-in person; empty if the session is missing, wrong or too old. */
    Optional<Visitor> visitor(String sessionToken);

    /** Called for every request to the API. Throws if this person is sending too much. */
    void requireCalm(Visitor visitor, boolean changesSomething);

    /** Called for every text that a person sends. Throws if it must not be used. */
    void requireAllowed(Visitor visitor, String text);

    /** Lets everyone do everything. For tests only. */
    static Gate open() {
        return new Gate() {
            @Override
            public Optional<Visitor> visitor(String sessionToken) {
                return Optional.of(new Visitor("Tester", Role.ADMIN));
            }

            @Override
            public void requireCalm(Visitor visitor, boolean changesSomething) {
                // Tests may send as much as they like.
            }

            @Override
            public void requireAllowed(Visitor visitor, String text) {
                // Tests may send any text.
            }
        };
    }
}
