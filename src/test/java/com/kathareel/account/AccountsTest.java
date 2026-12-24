package com.kathareel.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.ManualClock;
import com.kathareel.database.TestDatabase;
import com.kathareel.guard.RateLimitException;
import com.kathareel.web.Role;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class AccountsTest {

    private final ManualClock clock = new ManualClock();

    @Test
    void createsTheFirstUsersOnceWithDifferentRoles() {
        TestDatabase.use(database -> {
            Accounts accounts = new Accounts(database, clock);
            accounts.createFirstUsers("123456");
            accounts.createFirstUsers("another");

            assertEquals(2, accounts.findAll().size());
            User chirag = accounts.findBySession(accounts.signIn("chirag", "123456")).orElseThrow();
            assertEquals(Role.CREATOR, chirag.role());
            assertTrue(chirag.startingPassword());
            assertFalse(chirag.passwordHash().contains("123456"));
            assertEquals(Role.ADMIN,
                    accounts.findBySession(accounts.signIn("Admin", "123456")).orElseThrow().role());
        });
    }

    @Test
    void sessionsEndWithTimeSigningOutOrANewPassword() {
        TestDatabase.use(database -> {
            Accounts accounts = new Accounts(database, clock);
            accounts.createFirstUsers("123456");

            String signedOut = accounts.signIn("Admin", "123456");
            accounts.signOut(signedOut);
            assertTrue(accounts.findBySession(signedOut).isEmpty());

            String old = accounts.signIn("Admin", "123456");
            clock.advance(Accounts.SESSION_LENGTH.plusSeconds(1));
            assertTrue(accounts.findBySession(old).isEmpty());

            String other = accounts.signIn("Admin", "123456");
            assertThrows(IllegalArgumentException.class, () -> accounts.changePassword("Admin", "123456", "short"));
            accounts.changePassword("Admin", "123456", "a much better one");
            assertTrue(accounts.findBySession(other).isEmpty());
            User admin = accounts.findBySession(accounts.signIn("Admin", "a much better one")).orElseThrow();
            assertFalse(admin.startingPassword());
        });
    }

    @Test
    void stopsPasswordGuessing() {
        TestDatabase.use(database -> {
            Accounts accounts = new Accounts(database, clock);
            accounts.createFirstUsers("123456");
            for (int i = 0; i < 5; i++) {
                assertThrows(IllegalArgumentException.class, () -> accounts.signIn("Admin", "wrong"));
            }

            assertThrows(RateLimitException.class, () -> accounts.signIn(" ADMIN ", "123456"));
            clock.advance(Duration.ofMinutes(5));
            accounts.signIn("Admin", "123456");
        });
    }

    @Test
    void someoneAlwaysStaysAdmin() {
        TestDatabase.use(database -> {
            Accounts accounts = new Accounts(database, clock);
            accounts.createFirstUsers("123456");
            assertThrows(IllegalArgumentException.class, () -> accounts.changeRole("Admin", Role.CREATOR));
            assertThrows(IllegalArgumentException.class, () -> accounts.add("chirag", Role.VIEWER, "longenough"));

            accounts.changeRole("Chirag", Role.ADMIN);
            accounts.changeRole("Admin", Role.VIEWER);

            assertEquals(Role.VIEWER, accounts.findAll().get(0).role());
        });
    }
}
