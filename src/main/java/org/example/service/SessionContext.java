package org.example.service;

import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;

public class SessionContext {

    private User currentUser;

    public void startSession(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null.");
        }
        this.currentUser = user;
    }

    public void endSession() {
        if (currentUser == null) {
            throw new DomainException("No user logged in.");
        }
        currentUser = null;
    }

    public User getCurrentUser() {
        if (currentUser == null) {
            throw new DomainException("Please log in.");
        }
        return currentUser;
    }

    public User requireAdmin() {
        User user = getCurrentUser();

        if (user.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "Access denied. Admin privileges required.");
        }
        return user;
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