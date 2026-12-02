package com.abacus.users.adapter.out.persistence;

import com.abacus.users.application.port.out.UserRepository;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserError;
import com.abacus.users.domain.UserException;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
public class UserJpaAdapter implements UserRepository {

    private final UserSpringDataRepository repository;

    public UserJpaAdapter(UserSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<User> findById(Long id) {
        return repository.findById(id).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByIdForUpdate(Long id) {
        return repository.findLockedById(id).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByIdentifier(String identifier) {
        return repository.findByIdentifier(identifier).map(UserEntity::toDomain);
    }

    @Override
    public List<User> findAll() {
        return repository.findAllByOrderByIdAsc().stream().map(UserEntity::toDomain).toList();
    }

    @Override
    public List<User> findAllForUpdate() {
        return repository.findAllForUpdate().stream().map(UserEntity::toDomain).toList();
    }

    @Override
    public User save(User user) {
        try {
            return repository.saveAndFlush(UserEntity.from(user)).toDomain();
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "users_email_key".equals(violation.getConstraintName())) {
                    throw new UserException(UserError.EMAIL_ALREADY_EXISTS,
                            "An account with this email already exists.");
                }
            }
            throw exception;
        }
    }
}
