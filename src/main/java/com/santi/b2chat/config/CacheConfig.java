package com.santi.b2chat.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;

@Configuration
public class CacheConfig {

    // Por defecto Spring guarda los valores cacheados en Redis con
    // serializacion Java nativa -- nuestros DTOs (ProductResponse,
    // UserResponse) no implementan Serializable, asi que explotaria en
    // el primer intento de cachear. Se serializa a JSON (con Jackson,
    // igual que las respuestas HTTP) en su lugar: no requiere tocar los
    // DTOs, y de paso queda legible si se inspecciona Redis con
    // redis-cli. ObjectMapper propio (no el bean global) con
    // JavaTimeModule porque UserResponse tiene un LocalDateTime.
    @Bean
    public RedisCacheConfiguration cacheConfiguration() {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(objectMapper)));
    }
}
