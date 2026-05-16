package com.kbase.service;

import com.kbase.api.dto.AuthResponseDTO;
import com.kbase.api.request.AuthRequest;
import com.kbase.model.User;
import com.kbase.repository.UserRepository;
import com.kbase.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponseDTO register(AuthRequest request) {
        String password = request.getPassword();
        if (password.length() < 8 || password.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be between 8 and 128 characters");
        }
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user = userRepository.save(user);
        String token = jwtService.generateToken(user);
        AuthResponseDTO dto = new AuthResponseDTO();
        dto.setToken(token);
        dto.setUserId(user.getId());
        dto.setEmail(user.getEmail());
        return dto;
    }

    @Transactional(readOnly = true)
    public AuthResponseDTO login(AuthRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        String token = jwtService.generateToken(user);
        AuthResponseDTO dto = new AuthResponseDTO();
        dto.setToken(token);
        dto.setUserId(user.getId());
        dto.setEmail(user.getEmail());
        return dto;
    }
}
