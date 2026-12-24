package com.kathareel.account;

import com.kathareel.database.Database;
import com.kathareel.guard.ContentRules;
import com.kathareel.guard.RateLimiter;
import com.kathareel.web.Role;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Use cases for people: signing in and out, passwords and roles. */
public final class Accounts {

    /** People are signed out after this time without a click, a key or a scroll. */
    static final Duration IDLE_TIME = Duration.ofHours(1);

    private static final System.Logger LOG = System.getLogger(Accounts.class.getName());
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 200;
    private static final int TOKEN_BYTES = 32;
    private static final int SIGN_IN_TRIES = 5;
    private static final Duration SIGN_IN_WINDOW = Duration.ofMinutes(5);
    private static final int NEW_ACCOUNTS_PER_HOUR = 20;
    /** Checked when the name is unknown, so that the answer takes as long as for a real person. */
    private static final String NOBODY = Passwords.hash("nobody");

    private final AccountRepository repository;
    private final InstantSource clock;
    private final RateLimiter signInLimit;
    private final RateLimiter signUpLimit;
    private final SecureRandom random = new SecureRandom();

    public Accounts(Database database, InstantSource clock) {
        this.repository = new AccountRepository(database);
        this.clock = clock;
        this.signInLimit = new RateLimiter(SIGN_IN_TRIES, SIGN_IN_WINDOW, clock);
        this.signUpLimit = new RateLimiter(NEW_ACCOUNTS_PER_HOUR, Duration.ofHours(1), clock);
    }

    /** Creates the first people when there are none, so that somebody can sign in. */
    public void createFirstUsers(String startingPassword) {
        repository.deleteSessionsBefore(clock.instant());
        if (repository.findAll().isEmpty()) {
            repository.save(User.create("Chirag", Role.CREATOR, startingPassword));
            repository.save(User.create("Admin", Role.ADMIN, startingPassword));
            LOG.log(System.Logger.Level.INFO, "Created the users Chirag and Admin with the starting password");
        }
        // Work from before accounts existed, and stories made in the terminal, are Chirag's.
        repository.findByName("Chirag").ifPresent(chirag -> repository.giveIdeasWithoutOwnerTo(chirag.id()));
    }

    /** @return a session token; only its hash is saved */
    public String signIn(String name, String password) {
        String givenName = name == null ? "" : name;
        signInLimit.take(givenName.strip().toLowerCase(Locale.ROOT));
        Optional<User> user = repository.findByName(givenName);
        String savedHash = user.map(User::passwordHash).orElse(NOBODY);
        boolean correct = Passwords.matches(password == null ? "" : password, savedHash);
        if (user.isEmpty() || !correct) {
            LOG.log(System.Logger.Level.WARNING, "A sign-in failed");
            throw new IllegalArgumentException("The name or password is wrong.");
        }
        LOG.log(System.Logger.Level.INFO, "{0} signed in", user.get().name());
        return startSession(user.get());
    }

    /**
     * Creates an account that a person makes for themselves. It can create stories, and sees only its own.
     *
     * @return a session token, because the person is signed in at once
     */
    public String signUp(String name, String password) {
        signUpLimit.take("everyone");
        requireGood(password);
        ContentRules.checkInput(name == null ? "" : name);
        User user = new User(UUID.randomUUID(), name, Role.CREATOR, Passwords.hash(password), false);
        saveNew(user);
        LOG.log(System.Logger.Level.INFO, "{0} created an account", user.name());
        return startSession(user);
    }

    private String startSession(User user) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repository.saveSession(hash(token), user.id(), clock.instant().plus(IDLE_TIME));
        return token;
    }

    public Optional<User> findBySession(String token) {
        return token.isEmpty() ? Optional.empty() : repository.findBySession(hash(token), clock.instant());
    }

    /** Call this when the person does something. A session that already ended stays ended. */
    public void keepAlive(String token) {
        Instant now = clock.instant();
        repository.extendSession(hash(token), now, now.plus(IDLE_TIME));
    }

    /** Called when the app starts, so that everyone signs in again after a restart. */
    public void signEveryoneOut() {
        repository.deleteAllSessions();
    }

    public void signOut(String token) {
        repository.deleteSession(hash(token));
    }

    /** Also signs the person out everywhere, in case someone else knew the old password. */
    public void changePassword(String name, String oldPassword, String newPassword) {
        signInLimit.take("change " + name.toLowerCase(Locale.ROOT));
        User user = require(name);
        if (!Passwords.matches(oldPassword == null ? "" : oldPassword, user.passwordHash())) {
            throw new IllegalArgumentException("The current password is wrong.");
        }
        requireGood(newPassword);
        repository.save(new User(user.id(), user.name(), user.role(), Passwords.hash(newPassword), false));
        repository.deleteSessionsOf(user.id());
    }

    public List<User> findAll() {
        return repository.findAll();
    }

    /** The new person should replace this password after the first sign-in. */
    public void add(String name, Role role, String startingPassword) {
        requireGood(startingPassword);
        saveNew(User.create(name, role, startingPassword));
    }

    /** For someone who forgot their password. They are signed out everywhere and should choose their own again. */
    public void resetPassword(String name, String startingPassword) {
        requireGood(startingPassword);
        User user = require(name);
        repository.save(new User(user.id(), user.name(), user.role(), Passwords.hash(startingPassword), true));
        repository.deleteSessionsOf(user.id());
    }

    private void saveNew(User user) {
        if (repository.findByName(user.name()).isPresent()) {
            throw new IllegalArgumentException("There is already someone called " + user.name() + ".");
        }
        repository.save(user);
    }

    public void changeRole(String name, Role role) {
        User user = require(name);
        boolean lastAdmin = user.role() == Role.ADMIN
                && repository.findAll().stream().filter(each -> each.role() == Role.ADMIN).count() == 1;
        if (lastAdmin && role != Role.ADMIN) {
            throw new IllegalArgumentException("Someone must stay admin. Give another person that role first.");
        }
        repository.save(new User(user.id(), user.name(), role, user.passwordHash(), user.startingPassword()));
    }

    private User require(String name) {
        return repository.findByName(name == null ? "" : name)
                .orElseThrow(() -> new IllegalArgumentException("Nobody is called " + name + "."));
    }

    private static void requireGood(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("A new password needs at least " + MIN_PASSWORD_LENGTH
                    + " characters.");
        }
    }

    private static String hash(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }
}
