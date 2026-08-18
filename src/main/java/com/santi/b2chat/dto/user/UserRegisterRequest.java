package com.santi.b2chat.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRegisterRequest {

    // El regex exige forma de email valida Y dominio con TLD -- @Email
    // de Bean Validation no alcanza por si solo, porque no exige TLD
    // (dejaria pasar valores como "usuario@dominio" sin extension).
    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
            message = "el email debe incluir un dominio valido (ej: usuario@dominio.com)")
    private String email;

    @NotBlank
    private String name;

    @NotBlank
    private String address;
}
