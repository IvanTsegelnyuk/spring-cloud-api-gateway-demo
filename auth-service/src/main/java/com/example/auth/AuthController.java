package com.example.auth;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;

    public AuthController(AppUserRepository users, PasswordEncoder passwordEncoder, JwtTokenService tokenService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        AppUser user = users.findByUsername(request.username())
                .filter(foundUser -> passwordEncoder.matches(request.password(), foundUser.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bad credentials"));

        TokenDetails token = tokenService.issueToken(user.getUsername(), user.getRoles());
        return new LoginResponse(token.token(), token.tokenType(), token.expiresAt().toString(), user.getUsername(), token.roles());
    }

    @GetMapping("/users")
    public Iterable<UserResponse> users() {
        return users.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@RequestBody CreateUserRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }

        Set<String> roles = request.roles() == null || request.roles().isEmpty()
                ? Set.of("USER")
                : request.roles();

        AppUser user = users.save(new AppUser(
                request.username(),
                passwordEncoder.encode(request.password()),
                roles
        ));

        return UserResponse.from(user);
    }
}

record LoginRequest(String username, String password) {
}

record LoginResponse(String accessToken, String tokenType, String expiresAt, String username, Set<String> roles) {
}

record CreateUserRequest(String username, String password, Set<String> roles) {
}

record UserResponse(Long id, String username, Set<String> roles) {

    static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRoles());
    }
}

