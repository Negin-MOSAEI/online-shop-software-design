package org.example.service;

import org.example.model.entity.User;

import org.example.model.exception.DomainException;
import org.example.model.exception.UnauthorizedException;

public class SessionContext {

    private final AuthorizationPolicy authorizationPolicy;
    private User currentUser;

    public SessionContext(AuthorizationPolicy authorizationPolicy) {
        if (authorizationPolicy == null) {
            throw new IllegalArgumentException(
                    "AuthorizationPolicy cannot be null.");
        }
        this.authorizationPolicy = authorizationPolicy;
    }

    public void startSession(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null.");
        }
        this.currentUser = user;
    }

    public void endSession() {
        if (currentUser == null) {
            throw new UnauthorizedException("No user logged in.");
        }
        currentUser = null;
    }

    public User getCurrentUser() {
        return authorizationPolicy.requireAuthenticated(currentUser);
    }

    public User requireAdmin() {
        return authorizationPolicy.requireAdmin(currentUser);
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public void refreshCurrentUser(User user) {
        if (user != null
                && currentUser != null
                && currentUser.getId().equals(user.getId())) {
            currentUser = user;
        }
    }
}