package com.santi.b2chat.controller;

import com.santi.b2chat.dto.user.UserRegisterRequest;
import com.santi.b2chat.dto.user.UserResponse;
import com.santi.b2chat.security.CurrentUserContext;
import com.santi.b2chat.service.UserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "Users")
public class UserController {

    private final UserService userService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody UserRegisterRequest request) {
        log.info("POST /users - registrando usuario con email '{}'", request.getEmail());
        return userService.register(request);
    }

    // Sin id en la ruta a proposito -- mismo criterio que GET /orders: el
    // userId sale del JWT, asi que no hay ningun id que un cliente pueda
    // pedir que no sea el suyo propio. No hace falta chequeo de ownership,
    // porque no hay nada que "pedir distinto" de uno mismo.
    @GetMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<UserResponse> getOwnProfile() {
        Long userId = CurrentUserContext.get();
        log.info("GET /users/me - buscando perfil propio, userId={}", userId);
        return ResponseEntity.ok(userService.getUserById(userId));
    }
}
