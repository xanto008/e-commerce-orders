package com.santi.b2chat.service;

import com.santi.b2chat.dto.user.UserRegisterRequest;
import com.santi.b2chat.dto.user.UserResponse;
import com.santi.b2chat.exception.DuplicateEmailException;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public UserResponse register(UserRegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            log.warn("Intento de registro con email ya existente: {}", request.getEmail());
            throw new DuplicateEmailException(request.getEmail());
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setName(request.getName());
        user.setAddress(request.getAddress());

        User userSaved = userRepository.save(user);
        log.info("Usuario registrado: id={}", userSaved.getId());
        return toUserResponse(userSaved);
    }

    // Se asume que este id siempre viene de una sesion ya autenticada
    // (ej. pantalla "Mi perfil"), nunca escrito a mano por el cliente.
    //
    // Cacheado por id -- sin @CacheEvict porque no existe ningun
    // PUT/DELETE de usuario, nada puede volver obsoleto un usuario ya
    // cacheado (el TTL de CacheConfig es la unica red de seguridad).
    @Cacheable(value = "users", key = "#id")
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        log.info("Consultando usuario id={} en la BD (cache miss)", id);
        User user = userRepository.findById(id).orElseThrow();
        return toUserResponse(user);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getName(), user.getAddress(), user.getCreatedAt());
    }
}
