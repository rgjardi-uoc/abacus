package com.abacus.users.adapter.out.security;

import com.abacus.users.application.port.out.PasswordHasher;
import com.abacus.users.domain.PasswordPolicy;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BcryptPasswordHasher implements PasswordHasher {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
    private final String dummyHash;

    public BcryptPasswordHasher() {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        dummyHash = encoder.encode(Base64.getEncoder().encodeToString(random));
    }

    @Override
    public String encode(String password) {
        return encoder.encode(password);
    }

    @Override
    public boolean matches(String password, String hash) {
        if (!PasswordPolicy.canVerify(password)) {
            return false;
        }
        boolean matches = encoder.matches(password, hash == null ? dummyHash : hash);
        return hash != null && matches;
    }
}
