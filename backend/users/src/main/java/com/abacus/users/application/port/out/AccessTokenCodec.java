package com.abacus.users.application.port.out;

import com.abacus.users.domain.TokenClaims;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserSession;
import java.util.Optional;

public interface AccessTokenCodec {

    String encode(User user, UserSession session);

    Optional<TokenClaims> decode(String token);
}
