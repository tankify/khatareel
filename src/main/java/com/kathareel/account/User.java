package com.kathareel.account;

import com.kathareel.web.Role;
import java.util.UUID;

/** @param startingPassword true until the person chooses a password of their own */
public record User(UUID id, String name, Role role, String passwordHash, boolean startingPassword) {

    private static final int MAX_NAME_LENGTH = 40;

    public User {
        name = name == null ? "" : name.strip();
        if (!name.matches("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} ._-]*") || name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("A name has 1 to " + MAX_NAME_LENGTH
                    + " letters, numbers, spaces, dots or dashes.");
        }
        if (role == null) {
            throw new IllegalArgumentException("Choose a role.");
        }
    }

    static User create(String name, Role role, String startingPassword) {
        return new User(UUID.randomUUID(), name, role, Passwords.hash(startingPassword), true);
    }
}
