package com.abacus.users.application.port.out;

import com.abacus.users.domain.User;
import java.util.List;
import java.util.Optional;

public interface UserRepository {

    Optional<User> findById(Long id);

    Optional<User> findByEmail(String email);

    Optional<User> findByIdentifier(String identifier);

    List<User> findAll();

    User save(User user);
}
