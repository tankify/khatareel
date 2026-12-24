package com.kathareel.account;

import com.kathareel.database.Database;
import com.kathareel.guard.ContentRules;
import com.kathareel.guard.GuardrailException;
import com.kathareel.guard.RateLimiter;
import com.kathareel.guard.Tripwire;
import com.kathareel.web.Gate;
import com.kathareel.web.Visitor;
import java.time.Duration;
import java.time.InstantSource;
import java.util.Optional;

/** The real gate: sessions from the database, rate limits per person, guardrails and the tripwire. */
public final class AccountGate implements Gate {

    /** One screen loads up to about 40 pictures at once. */
    private static final int REQUESTS_PER_MINUTE = 600;
    private static final int CHANGES_PER_MINUTE = 120;

    private final Accounts accounts;
    private final Ownership ownership;
    private final Tripwire tripwire;
    private final RateLimiter allRequests;
    private final RateLimiter changes;

    public AccountGate(Accounts accounts, Database database, Tripwire tripwire, InstantSource clock) {
        this.accounts = accounts;
        this.ownership = new Ownership(database);
        this.tripwire = tripwire;
        this.allRequests = new RateLimiter(REQUESTS_PER_MINUTE, Duration.ofMinutes(1), clock);
        this.changes = new RateLimiter(CHANGES_PER_MINUTE, Duration.ofMinutes(1), clock);
    }

    @Override
    public Optional<Visitor> visitor(String sessionToken) {
        return accounts.findBySession(sessionToken).map(user -> new Visitor(user.id(), user.name(), user.role()));
    }

    @Override
    public void requireCalm(Visitor visitor, boolean changesSomething) {
        allRequests.take(visitor.name());
        if (changesSomething) {
            changes.take(visitor.name());
            tripwire.requireNotPaused(visitor.name());
        }
    }

    @Override
    public void requireAllowed(Visitor visitor, String text) {
        try {
            ContentRules.checkInput(text);
        } catch (GuardrailException e) {
            tripwire.hit(visitor.name(), e.topic());
            throw e;
        }
    }

    @Override
    public boolean owns(Visitor visitor, String field, String id) {
        return ownership.owns(visitor.id(), field, id);
    }

    @Override
    public boolean ownsFile(Visitor visitor, String name) {
        return ownership.ownsFile(visitor.id(), name);
    }
}
