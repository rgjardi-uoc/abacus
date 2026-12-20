package com.abacus.users.application.port.out;

public interface PasswordHasher {

    String encode(String password);

    boolean matches(String password, String hash);
}
