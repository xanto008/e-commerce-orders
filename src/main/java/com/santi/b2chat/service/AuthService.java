package com.santi.b2chat.service;

import com.santi.b2chat.dto.auth.AuthResponse;
import com.santi.b2chat.dto.auth.LoginRequest;
import com.santi.b2chat.exception.InvalidCredentialsException;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.UserRepository;
import com.santi.b2chat.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Login simplificado: solo requiere el email de un usuario ya
// registrado, sin password -- User no tiene ese campo. Es una
// limitacion de alcance conocida, no un descuido. El JWT emitido aca es
// el mismo que JwtAuthFilter valida en cada request protegido.
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final JwtService jwtService;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> {
                    log.warn("Intento de login con email no registrado: {}", request.getEmail());
                    return new InvalidCredentialsException();
                });

        String token = jwtService.generateToken(user.getId());
        log.info("Login exitoso: userId={}", user.getId());
        return new AuthResponse(token);
    }
}
