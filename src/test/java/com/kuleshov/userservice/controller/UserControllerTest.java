package com.kuleshov.userservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kuleshov.userservice.dto.PaymentCardResponse;
import com.kuleshov.userservice.dto.UserRequest;
import com.kuleshov.userservice.dto.UserResponse;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.exception.DuplicateResourceException;
import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.mapper.UserMapper;
import com.kuleshov.userservice.security.AccessGuard;
import com.kuleshov.userservice.security.JwtAuthenticationFilter;
import com.kuleshov.userservice.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;



@WebMvcTest(
        controllers = UserController.class,
        properties = {
                "spring.cache.type=none",
                "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
        },
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthenticationFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UserController web layer tests")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserMapper userMapper;

    @MockitoBean
    private AccessGuard accessGuard;

    private User testUser;
    private UserResponse testResponse;
    private UserRequest validRequest;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Ivan");
        testUser.setSurname("Ivanov");
        testUser.setEmail("ivan@test.com");
        testUser.setBirthDate(LocalDate.of(1990, 5, 15));
        testUser.setActive(true);

        testResponse = new UserResponse(
                1L, "Ivan", "Ivanov",
                LocalDate.of(1990, 5, 15),
                "ivan@test.com", true,
                LocalDateTime.of(2026, 12, 8, 10, 0),
                LocalDateTime.of(2026, 12, 8, 10, 0),
                List.<PaymentCardResponse>of()
        );

        validRequest = new UserRequest("Ivan", "Ivanov", LocalDate.of(1990, 5, 15), "ivan@test.com");
    }

    @Test
    @DisplayName("POST /users: should return 201 when request is valid")
    void createUser_shouldReturn201() throws Exception {
        when(userMapper.toEntity(any(UserRequest.class))).thenReturn(testUser);
        when(userService.createUser(any(User.class))).thenReturn(testUser);
        when(userMapper.toResponse(any(User.class))).thenReturn(testResponse);

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("ivan@test.com"));
    }

    @Test
    @DisplayName("POST /users: should return 400 when name blank and email invalid")
    void createUser_whenInvalid_shouldReturn400() throws Exception {
        String body = """
                {
                  "name": "",
                  "surname": "Ivanov",
                  "email": "not-an-email"
                }
                """;

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("Name must not be blank")))
                .andExpect(jsonPath("$.path").value("/api/v1/users"));
    }

    @Test
    @DisplayName("POST /users: should return 409 when email already exists")
    void createUser_whenDuplicate_shouldReturn409() throws Exception {
        when(userMapper.toEntity(any(UserRequest.class))).thenReturn(testUser);
        when(userService.createUser(any(User.class)))
                .thenThrow(new DuplicateResourceException("User with email ivan@test.com already exists"));

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(containsString("already exists")));
    }

    @Test
    @DisplayName("GET /users/{id}: should return 200 with user")
    void getUser_shouldReturn200() throws Exception {
        when(userService.getByIdAsResponse(1L)).thenReturn(testResponse);

        mockMvc.perform(get("/api/v1/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Ivan"))
                .andExpect(jsonPath("$.cards").isArray());
    }

    @Test
    @DisplayName("GET /users/{id}: should return 404 when user not found")
    void getUser_whenNotFound_shouldReturn404() throws Exception {
        when(userService.getByIdAsResponse(999L))
                .thenThrow(new NotFoundException("User not found with id: 999"));

        mockMvc.perform(get("/api/v1/users/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(containsString("999")));
    }

    @Test
    @DisplayName("GET /users: should return 200 with pagination metadata")
    void getAllUsers_shouldReturn200WithPage() throws Exception {
        Page<UserResponse> page = new PageImpl<>(List.of(testResponse), Pageable.ofSize(2), 1);
        when(userService.getAllAsResponses(any(), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/users")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    @DisplayName("GET /users: should pass filters to service")
    void getAllUsers_withFilters_shouldReturn200() throws Exception {
        Page<UserResponse> page = new PageImpl<>(List.of(testResponse), Pageable.ofSize(20), 1);
        when(userService.getAllAsResponses(any(), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/users")
                        .param("name", "ivan")
                        .param("active", "true"))
                .andExpect(status().isOk());

        verify(userService).getAllAsResponses(any(), any(Pageable.class));
    }

    @Test
    @DisplayName("PUT /users/{id}: should return 200 with updated user")
    void updateUser_shouldReturn200() throws Exception {
        UserResponse updatedResponse = new UserResponse(
                1L, "Ivan", "Petrov",
                LocalDate.of(1990, 5, 15),
                "ivan@test.com", true,
                LocalDateTime.of(2026, 12, 8, 10, 0),
                LocalDateTime.of(2026, 12, 8, 12, 0),
                List.<PaymentCardResponse>of()
        );

        when(userService.getById(1L)).thenReturn(testUser);
        when(userService.updateUser(eq(1L), any(User.class))).thenReturn(testUser);
        when(userMapper.toResponse(any(User.class))).thenReturn(updatedResponse);

        mockMvc.perform(put("/api/v1/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.surname").value("Petrov"));
    }

    @Test
    @DisplayName("PATCH /users/{id}/activate: should return 200")
    void activateUser_shouldReturn200() throws Exception {
        mockMvc.perform(patch("/api/v1/users/1/activate"))
                .andExpect(status().isOk());

        verify(userService).activate(1L);
    }

    @Test
    @DisplayName("PATCH /users/{id}/deactivate: should return 200")
    void deactivateUser_shouldReturn200() throws Exception {
        mockMvc.perform(patch("/api/v1/users/1/deactivate"))
                .andExpect(status().isOk());

        verify(userService).deactivate(1L);
    }

    @Test
    @DisplayName("DELETE /users/{id}: should return 204 without body")
    void deleteUser_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/v1/users/1"))
                .andExpect(status().isNoContent());

        verify(userService).deleteById(1L);
    }
}