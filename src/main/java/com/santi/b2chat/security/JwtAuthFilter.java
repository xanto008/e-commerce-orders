package com.santi.b2chat.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.santi.b2chat.exception.ErrorResponse;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

// Se registra automaticamente para TODAS las rutas (Spring Boot registra
// cualquier bean Filter con patron /* por defecto) salvo las que
// shouldNotFilter excluye explicitamente: login (todavia no hay token),
// el registro de usuario (tiene que poder crearse sin estar logueado), y
// los recursos de Swagger/OpenAPI (la UI y su spec JSON tienen que poder
// cargar sin token para que el propio boton "Authorize" funcione).
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private static final List<String> PUBLIC_PATH_PREFIXES = List.of(
            "/swagger-ui", "/v3/api-docs");

    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // getRequestURI() (no getServletPath()): con el mapping por defecto
        // del DispatcherServlet, getServletPath() puede devolver vacio y
        // dejar todo el path en getPathInfo() -- getRequestURI() siempre
        // trae la ruta completa, sin depender de como quedo mapeado el
        // servlet.
        String path = request.getRequestURI();
        boolean esLogin = "/auth/login".equals(path);
        boolean esRegistroDeUsuario = "/users".equals(path) && "POST".equalsIgnoreCase(request.getMethod());
        boolean esRutaPublicaDeSwagger = PUBLIC_PATH_PREFIXES.stream().anyMatch(path::startsWith);
        return esLogin || esRegistroDeUsuario || esRutaPublicaDeSwagger;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String header = request.getHeader(AUTH_HEADER);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            respondUnauthorized(response, "Falta el header Authorization con un token Bearer");
            return;
        }

        String token = header.substring(BEARER_PREFIX.length());
        try {
            Long userId = jwtService.extractUserId(token);
            CurrentUserContext.set(userId);
            filterChain.doFilter(request, response);
        } catch (JwtException ex) {
            respondUnauthorized(response, "Token invalido o expirado");
        } finally {
            CurrentUserContext.clear();
        }
    }

    private void respondUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse error = new ErrorResponse(LocalDateTime.now(), HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(), message, null);
        response.getWriter().write(objectMapper.writeValueAsString(error));
    }
}
