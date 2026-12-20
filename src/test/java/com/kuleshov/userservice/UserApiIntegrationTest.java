package com.kuleshov.userservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "spring.cache.type=none",
        "jwt.jwk-set-uri=",
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
@DisplayName("User API integration: real PostgreSQL + JWT security + ownership")
class UserApiIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final String HMAC_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDb() {
        jdbcTemplate.execute("TRUNCATE TABLE payment_cards, users RESTART IDENTITY CASCADE");
    }

    private String bearer(long userId, String role, String login) {
        try {
            byte[] secret = Base64.getDecoder().decode(HMAC_SECRET);
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .subject(String.valueOf(userId))
                    .claim("role", role)
                    .claim("login", login)
                    .claim("type", "ACCESS")
                    .issueTime(new Date())
                    .expirationTime(Date.from(Instant.now().plusSeconds(600)))
                    .build();
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secret));
            return "Bearer " + jwt.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot create test JWT", ex);
        }
    }

    private long createUser(String token, String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "Ivan",
                "surname", "Petrov",
                "birthDate", "1990-05-15",
                "email", email));
        String response = mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    @DisplayName("profile creation requires ADMIN; USER gets 403 and unauthenticated gets 401")
    void createUser_shouldRequireAdmin() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "Ivan", "surname", "Petrov", "email", "ivan@example.com"));

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(7L, "USER", "ivan@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Long.class)).isZero();
    }

    @Test
    @DisplayName("duplicate email -> 409")
    void createUser_duplicateEmail_shouldReturn409() throws Exception {
        String admin = bearer(99L, "ADMIN", "admin");
        createUser(admin, "ivan@example.com");

        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Other", "surname", "Person", "email", "ivan@example.com"))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("profile read: owner and ADMIN allowed, foreign USER forbidden; list requires ADMIN")
    void readUser_shouldEnforceOwnership() throws Exception {
        String admin = bearer(99L, "ADMIN", "admin");
        long userId = createUser(admin, "ivan@example.com");

        String owner = bearer(userId, "USER", "ivan@example.com");
        String other = bearer(999L, "USER", "petr@example.com");

        mockMvc.perform(get("/api/v1/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ivan"))
                .andExpect(jsonPath("$.cards.length()").value(0));

        mockMvc.perform(get("/api/v1/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, other))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("by-email: owner and ADMIN allowed, another USER forbidden")
    void findByEmail_shouldEnforceOwnership() throws Exception {
        String admin = bearer(99L, "ADMIN", "admin");
        long userId = createUser(admin, "ivan@example.com");

        mockMvc.perform(get("/api/v1/users/by-email")
                        .param("email", "ivan@example.com")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userId, "USER", "ivan@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId));

        mockMvc.perform(get("/api/v1/users/by-email")
                        .param("email", "ivan@example.com")
                        .header(HttpHeaders.AUTHORIZATION, bearer(999L, "USER", "petr@example.com")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/by-email")
                        .param("email", "ivan@example.com")
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("cards: owner can create/read/update/deactivate/delete, foreign USER gets 403")
    void cards_shouldEnforceOwnership() throws Exception {
        String admin = bearer(99L, "ADMIN", "admin");
        long userId = createUser(admin, "ivan@example.com");
        String owner = bearer(userId, "USER", "ivan@example.com");
        String other = bearer(999L, "USER", "petr@example.com");

        String cardBody = objectMapper.writeValueAsString(Map.of(
                "number", "1234567812345678",
                "holder", "IVAN PETROV",
                "expirationDate", "12/2030"));

        String created = mockMvc.perform(post("/api/v1/cards/users/" + userId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cardBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long cardId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(post("/api/v1/cards/users/" + userId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cardBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.length()").value(1));

        mockMvc.perform(get("/api/v1/cards/users/" + userId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/v1/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, other))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/cards/" + cardId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Long.class)).isZero();
    }
}
