package com.kathareel.asset.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AssetTest {

    private final Asset drawn = asset("Yuvraj").withPicture("one.png");

    @Test
    void cannotBeLockedWithoutAPicture() {
        assertThrows(IllegalArgumentException.class, () -> asset("Yuvraj").lock());
        assertTrue(drawn.lock().current().locked());
    }

    @Test
    void aLockedLookNeverChangesAndEditingStartsTheNextVersion() {
        Asset locked = drawn.lock();
        Asset edited = locked.edit("the boy in the red cap", "Red cap");

        assertThrows(IllegalArgumentException.class, () -> locked.withPicture("two.png"));
        assertEquals(2, edited.current().number());
        assertFalse(edited.current().locked());
        assertFalse(edited.current().id().equals(locked.current().id()));
    }

    @Test
    void editingAnOpenLookKeepsTheVersionButDropsThePicture() {
        Asset edited = drawn.edit("the boy in the red cap", "Red cap");

        assertEquals(1, edited.current().number());
        assertEquals("", edited.current().picture());
    }

    @Test
    void updatingACastKeepsApprovedLooks() {
        UUID storyId = UUID.randomUUID();
        Asset locked = drawn.lock();
        Cast old = new Cast(storyId, List.of(locked, asset("Old friend")));

        Cast updated = old.updateTo(new Cast(storyId, List.of(asset("yuvraj"), asset("Kabir"))));

        assertEquals(2, updated.assets().size());
        assertEquals(locked.current(), updated.assets().get(0).current());
        assertEquals("Kabir", updated.assets().get(1).name());
    }

    private static Asset asset(String name) {
        return Asset.create(AssetType.CHARACTER, name, List.of(), "the boy in the blue cap", "Blue cap");
    }
}
