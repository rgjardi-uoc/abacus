package com.abacus.users.application.port.in;

import com.abacus.users.domain.User;
import com.abacus.users.domain.UserRole;
import java.util.List;

public interface UserUseCase {

    User register(String fullName, String email, String password);

    User getUser(Long id);

    List<User> listUsers();

    User updateUser(Long id, String fullName, String email, UserRole role, boolean active);
}
