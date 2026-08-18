package com.santi.b2chat.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

// Define el esquema de seguridad "bearerAuth" que usan los controllers
// via @SecurityRequirement -- esto es lo que hace aparecer el boton
// "Authorize" en Swagger UI: se pega el token una sola vez ahi, y se
// agrega solo al header Authorization de cada request de prueba
// posterior (sin esto, "Try it out" en un endpoint protegido daria 401).
@OpenAPIDefinition(
        info = @Info(
                title = "B2Chat - Sistema de Gestion de Pedidos",
                version = "v1",
                description = "API de gestion de pedidos de e-commerce: usuarios, catalogo de productos y pedidos con control de stock."
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
@Configuration
public class OpenApiConfig {
}
