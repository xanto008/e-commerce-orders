package com.santi.b2chat.repository;

import com.santi.b2chat.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    // Usado solo por el login -- a diferencia de existsByEmail (chequeo de
    // duplicados en el registro), acá hace falta la entidad completa para
    // sacarle el id y emitir el JWT.
    Optional<User> findByEmail(String email);
}
