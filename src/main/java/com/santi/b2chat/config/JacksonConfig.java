package com.santi.b2chat.config;

import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JacksonConfig {

    /**
     * Por defecto Jackson "coerciona" (convierte silenciosamente) numeros y
     * booleanos del JSON a String cuando el campo destino es String
     * (ej. {"name": 1} -> "1"), lo que deja pasar valores que deberian
     * rechazarse antes de que corra Bean Validation. Esto lo desactiva:
     * un numero/booleano donde se espera un String ahora falla la
     * deserializacion (HttpMessageNotReadableException -> 400, ver
     * GlobalExceptionHandler).
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer strictStringCoercionCustomizer() {
        return builder -> builder.postConfigurer(mapper ->
                mapper.coercionConfigFor(LogicalType.Textual)
                        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
