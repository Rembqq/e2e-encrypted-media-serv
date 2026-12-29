package org.example.e2eencryptedmediaserv.server.controller;


import org.example.e2eencryptedmediaserv.server.model.dto.EncryptionVerifierRequest;
import org.example.e2eencryptedmediaserv.server.security.JwtUtil;
import org.example.e2eencryptedmediaserv.server.model.User;
import org.example.e2eencryptedmediaserv.server.model.dto.CredentialsRequest;
import org.example.e2eencryptedmediaserv.server.security.CustomUserDetails;
import org.example.e2eencryptedmediaserv.server.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.security.SecureRandom;
import java.util.Base64;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final boolean registrationEnabled;

    public AuthController(AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtUtil jwtUtil,
                          @Value("${app.security.registration-enabled}") boolean registrationEnabled) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.registrationEnabled = registrationEnabled;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody CredentialsRequest request) {
        if (!registrationEnabled) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        String username = request.username();
        String password = request.password();

        if (password.length() < 12) {
            return ResponseEntity.badRequest().body("Password must be at least 12 characters");
        }

        if(userRepository.findByUsername(username).isPresent()) {
            return ResponseEntity.badRequest().body("Username already exists");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setEncryptionSalt(createEncryptionSalt());

        userRepository.save(user);
        return ResponseEntity.ok("User registered successfully");
    }

    @GetMapping("/encryption-verifier")
    public ResponseEntity<Map<String, String>> getEncryptionVerifier(@AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return ResponseEntity.ok(Collections.singletonMap("verifier", user.getEncryptionVerifier()));
    }

    @PutMapping("/encryption-verifier")
    public ResponseEntity<Void> saveEncryptionVerifier(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody EncryptionVerifierRequest request) {
        if(currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if(user.getEncryptionVerifier() != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        user.setEncryptionVerifier(request.verifier());
        userRepository.save(user);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody CredentialsRequest request) {
        String username = request.username();
        String password = request.password();

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password));

        String jwt = jwtUtil.generateToken(authentication);

        return ResponseEntity.ok(Map.of("token", jwt));
    }

    @GetMapping("/encryption-salt")
    public ResponseEntity<?> getEncryptionSalt(@AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return ResponseEntity.ok(Map.of("salt", user.getEncryptionSalt() == null ? "" : user.getEncryptionSalt()));
    }

    private String createEncryptionSalt() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
