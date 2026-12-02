package com.abacus.users.adapter.in.rest;

import com.abacus.users.application.port.in.AuthenticationUseCase;
import com.abacus.users.application.port.in.UserUseCase;
import com.abacus.users.domain.LoginResult;
import com.abacus.users.domain.SessionIdentity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserUseCase users;
    private final AuthenticationUseCase authentication;

    public UserController(UserUseCase users, AuthenticationUseCase authentication) {
        this.users = users;
        this.authentication = authentication;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView register(@Valid @RequestBody RegisterRequest request) {
        return UserView.from(users.register(request.fullName(), request.email(), request.password()));
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authentication.login(request.identifier(), request.password());
        return new LoginResponse(result.accessToken(), "Bearer", result.expiresAt(), UserView.from(result.user()));
    }

    @GetMapping("/me")
    public UserView currentUser(@AuthenticationPrincipal SessionIdentity identity) {
        return UserView.from(users.getUser(identity.userId()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal SessionIdentity identity) {
        authentication.logout(identity.sessionId());
    }

    public record RegisterRequest(
            @NotBlank(message = "Full name is required.")
            @Size(max = 120, message = "Full name must contain at most 120 characters.") String fullName,
            @NotBlank(message = "Email is required.")
            @Email(message = "Email must be valid.")
            @Size(max = 180, message = "Email must contain at most 180 characters.") String email,
            String password) {

        public RegisterRequest {
            fullName = fullName == null ? null : fullName.strip();
            email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
        }

        @Override
        public String toString() {
            return "RegisterRequest";
        }
    }

    public record LoginRequest(
            @NotBlank(message = "Identifier is required.") String identifier,
            @NotBlank(message = "Password is required.") String password) {

        @Override
        public String toString() {
            return "LoginRequest";
        }
    }

    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, UserView user) {

        @Override
        public String toString() {
            return "LoginResponse[tokenType=" + tokenType + ", expiresAt=" + expiresAt + "]";
        }
    }
}
