package org.example.service;

import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;

public class AuthorizationPolicy {

    public User requireAuthenticated(User user) {
        if (user == null) {
            throw new DomainException("Please log in.");
        }
        return user;
    }

    public User requireAdmin(User user) {
        User authenticatedUser = requireAuthenticated(user);

        if (authenticatedUser.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "Access denied. Admin privileges required.");
        }

        return authenticatedUser;
    }
}