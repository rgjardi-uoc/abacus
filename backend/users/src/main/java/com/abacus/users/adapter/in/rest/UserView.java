package com.abacus.users.adapter.in.rest;

import com.abacus.users.domain.User;
import com.abacus.users.domain.UserRole;

public record UserView(Long id, String fullName, String email, String username, UserRole role, boolean active) {

    public static UserView from(User user) {
        return new UserView(user.id(), user.fullName(), user.email(), user.username(), user.role(), user.active());
    }
}
