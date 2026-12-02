package com.abacus.users.application.port.in;

import com.abacus.users.domain.LoginResult;
import com.abacus.users.domain.SessionIdentity;
import java.util.Optional;

public interface AuthenticationUseCase {

    LoginResult login(String identifier, String password);

    Optional<SessionIdentity> authenticate(String token);

    void logout(Long sessionId);
}
