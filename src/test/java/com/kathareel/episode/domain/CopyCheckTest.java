package com.kathareel.episode.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CopyCheckTest {

    private final CopyCheck check = new CopyCheck("Yuvraj leaps off the bench, leaving his bat behind.");

    @Test
    void seesACopyThroughPunctuationAndCapitals() {
        assertEquals(1.0, check.copiedShare("YUVRAJ leaps off the bench leaving his bat behind!"));
    }

    @Test
    void acceptsNewEventsWithTheSameNames() {
        assertEquals(0.0, check.copiedShare("Yuvraj hides the bat because his sister Meera is watching."));
    }

    @Test
    void measuresAPartialCopyAndIgnoresVeryShortTexts() {
        double share = check.copiedShare("Yuvraj leaps off the bench and runs to the gate");

        assertTrue(share > 0.1 && share < 0.5);
        assertEquals(0.0, check.copiedShare("Yuvraj leaps"));
    }
}
