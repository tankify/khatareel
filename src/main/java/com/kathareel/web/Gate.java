package com.kathareel.web;

import java.util.Optional;
import java.util.UUID;

/** Decides who may come in and what they may send. The server asks it before every request. */
public interface Gate {

    /** Finds the signed-in person; empty if the session is missing, wrong or too old. */
    Optional<Visitor> visitor(String sessionToken);

    /** Called for every request to the API. Throws if this person is sending too much. */
    void requireCalm(Visitor visitor, boolean changesSomething);

    /** Called for every text that a person sends. Throws if it must not be used. */
    void requireAllowed(Visitor visitor, String text);

    /**
     * Does this belong to the visitor? Called for every ID that a request names.
     *
     * @param field the name of the field that holds the ID, such as "episodeId"
     */
    boolean owns(Visitor visitor, String field, String id);

    /** Does the picture, sound or video with this name belong to the visitor? */
    boolean ownsFile(Visitor visitor, String name);

    /** Lets everyone do everything. For tests only. */
    static Gate open() {
        return new Gate() {
            private final Visitor tester = new Visitor(new UUID(0, 1), "Tester", Role.ADMIN);

            @Override
            public Optional<Visitor> visitor(String sessionToken) {
                return Optional.of(tester);
            }

            @Override
            public void requireCalm(Visitor visitor, boolean changesSomething) {
                // Tests may send as much as they like.
            }

            @Override
            public void requireAllowed(Visitor visitor, String text) {
                // Tests may send any text.
            }

            @Override
            public boolean owns(Visitor visitor, String field, String id) {
                return true;
            }

            @Override
            public boolean ownsFile(Visitor visitor, String name) {
                return true;
            }
        };
    }
}
