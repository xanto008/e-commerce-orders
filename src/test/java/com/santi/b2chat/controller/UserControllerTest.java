package com.santi.b2chat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.santi.b2chat.dto.user.UserRegisterRequest;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.UserRepository;
import com.santi.b2chat.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// @Transactional en un test: cada metodo corre dentro de una transaccion
// que se revierte automaticamente al terminar -- la Postgres real queda
// limpia entre tests, sin necesidad de borrar nada a mano.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CacheManager cacheManager;

    private String bearerTokenFor(Long userId) {
        return "Bearer " + jwtService.generateToken(userId);
    }

    // Ver el mismo comentario en ProductControllerTest -- @Transactional
    // no revierte Redis.
    @BeforeEach
    void limpiarCacheDeUsuarios() {
        cacheManager.getCache("users").clear();
    }

    // POST /users esta excluido del filtro JWT a proposito (JwtAuthFilter.
    // shouldNotFilter) -- hay que poder registrarse sin estar logueado
    // todavia.
    @Test
    void shouldRegisterUserAndReturn201() throws Exception {
        UserRegisterRequest request = new UserRegisterRequest("santi.test@correo.com", "Santi", "Calle 123");

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.email").value("santi.test@correo.com"));
    }

    @Test
    void shouldRejectDuplicateEmailWith409() throws Exception {
        UserRegisterRequest request = new UserRegisterRequest("duplicado@correo.com", "Santi", "Calle 123");

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("duplicado@correo.com")));
    }

    @Test
    void shouldRejectEmailWithoutValidDomainWith400() throws Exception {
        UserRegisterRequest request = new UserRegisterRequest("santi@freela", "Santi", "Calle 123");

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void shouldRejectJsonWithInvalidFieldTypeWith400() throws Exception {
        String jsonConCampoInvalido = "{\"email\": \"santi@correo.com\", \"name\": 1, \"address\": \"Calle 123\"}";

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConCampoInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("name")));
    }

    // GET /users/me SI esta protegido -- necesita el token del usuario
    // que consulta. Sin id en la ruta, no hace falta un test de "ver el
    // perfil de otro usuario" -- no hay ningun id que pedir distinto del
    // propio (mismo criterio que GET /orders).
    @Test
    void shouldGetOwnProfile() throws Exception {
        User user = userRepository.save(new User(null, "consulta@correo.com", "Santi", "Calle 123", null));

        mockMvc.perform(get("/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("consulta@correo.com"));
    }

    @Test
    void shouldRejectWithoutTokenWith401() throws Exception {
        mockMvc.perform(get("/users/me"))
                .andExpect(status().isUnauthorized());
    }
}
