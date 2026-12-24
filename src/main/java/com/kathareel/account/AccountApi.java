package com.kathareel.account;

import com.kathareel.web.Role;
import com.kathareel.web.Visitor;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import com.kathareel.web.WebServer.Session;
import java.util.List;
import java.util.Map;

/** Offers signing in, passwords and people to the web screen. */
public final class AccountApi implements WebFeature {

    private static final Map<String, Boolean> DONE = Map.of("done", true);

    private final Accounts accounts;

    public AccountApi(Accounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public void addTo(WebServer server) {
        server.postSession("/api/session/sign-in", SignInRequest.class, this::signIn);
        server.postSession("/api/session/sign-up", SignInRequest.class, this::signUp);
        server.postSession("/api/session/sign-out", EmptyRequest.class, (session, request) -> signOut(session));
        server.postSession("/api/session/active", EmptyRequest.class, (session, request) -> {
            accounts.keepAlive(session.token());
            return DONE;
        });
        server.getAs("/api/session", Role.VIEWER, this::me);
        server.postSecret("/api/session/password", Role.VIEWER, PasswordRequest.class, this::changePassword);
        server.getAs("/api/users", Role.ADMIN, visitor -> users());
        server.postSecret("/api/users/add", Role.ADMIN, AddRequest.class, (visitor, request) -> {
            accounts.add(request.name(), request.role(), request.password());
            return users();
        });
        server.postSecret("/api/users/password", Role.ADMIN, AddRequest.class, (visitor, request) -> {
            accounts.resetPassword(request.name(), request.password());
            return users();
        });
        server.postAs("/api/users/role", Role.ADMIN, RoleRequest.class, (visitor, request) -> {
            accounts.changeRole(request.name(), request.role());
            return users();
        });
    }

    private Object signIn(Session session, SignInRequest request) {
        session.start(accounts.signIn(request.name(), request.password()));
        return DONE;
    }

    private Object signUp(Session session, SignInRequest request) {
        session.start(accounts.signUp(request.name(), request.password()));
        return DONE;
    }

    private Object signOut(Session session) {
        accounts.signOut(session.token());
        session.end();
        return DONE;
    }

    private UserView me(Visitor visitor) {
        return users().stream().filter(user -> user.name().equals(visitor.name())).findFirst().orElseThrow();
    }

    private Object changePassword(Visitor visitor, PasswordRequest request) {
        accounts.changePassword(visitor.name(), request.oldPassword(), request.newPassword());
        return DONE;
    }

    private List<UserView> users() {
        return accounts.findAll().stream().map(UserView::of).toList();
    }

    record SignInRequest(String name, String password) {
    }

    record EmptyRequest() {
    }

    record PasswordRequest(String oldPassword, String newPassword) {
    }

    record AddRequest(String name, Role role, String password) {
    }

    record RoleRequest(String name, Role role) {
    }

    record UserView(String name, Role role, boolean startingPassword) {

        static UserView of(User user) {
            return new UserView(user.name(), user.role(), user.startingPassword());
        }
    }
}
