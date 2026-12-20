package com.abacus.users.adapter.in.rest;

import com.abacus.users.application.port.in.UserUseCase;
import com.abacus.users.domain.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserUseCase users;

    public AdminUserController(UserUseCase users) {
        this.users = users;
    }

    @GetMapping
    public List<UserView> listUsers() {
        return users.listUsers().stream().map(UserView::from).toList();
    }

    @PutMapping("/{id}")
    public UserView updateUser(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return UserView.from(users.updateUser(id, request.fullName(), request.email(), request.role(), request.active()));
    }

    public record UpdateUserRequest(
            @NotBlank(message = "Full name is required.")
            @Size(max = 120, message = "Full name must contain at most 120 characters.") String fullName,
            @NotBlank(message = "Email is required.")
            @Email(message = "Email must be valid.")
            @Size(max = 180, message = "Email must contain at most 180 characters.") String email,
            @NotNull(message = "Role is required.") UserRole role,
            @NotNull(message = "Active status is required.") Boolean active) {

        public UpdateUserRequest {
            fullName = fullName == null ? null : fullName.strip();
            email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
        }
    }
}
