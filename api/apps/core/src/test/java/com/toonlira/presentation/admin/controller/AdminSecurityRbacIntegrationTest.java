package com.toonlira.presentation.admin.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.infrastructure.persistence.mongo.MongoTestContainerConfig;

/**
 * Matriz completa de integração RBAC com Spring Security ativo para toda a
 * superfície administrativa ({@code /api/admin/**}, {@code /api/tags/admin/**},
 * {@code /api/labels/admin} e escrita em {@code /api/tags}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MongoTestContainerConfig.class)
@DisplayName("Admin Security RBAC — Integração")
@Tag("testcontainers")
class AdminSecurityRbacIntegrationTest {

    private static final List<String> ADMIN_ONLY_GET_ENDPOINTS = List.of(
            "/api/admin/dashboard/metrics",
            "/api/admin/dashboard/content-metrics",
            "/api/admin/users",
            "/api/admin/titles",
            "/api/admin/chapters",
            "/api/admin/events",
            "/api/admin/groups",
            "/api/admin/stores",
            "/api/admin/payments",
            "/api/admin/payments/summary",
            "/api/admin/subscriptions",
            "/api/admin/subscriptions/summary",
            "/api/admin/subscriptions/plans"
    );

    private static final List<String> ADMIN_OR_MODERATOR_GET_ENDPOINTS = List.of(
            "/api/admin/news",
            "/api/tags/admin",
            "/api/labels/admin?type=news_category"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepositoryPort userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenPort tokenPort;

    private String adminToken;
    private String moderatorToken;
    private String memberToken;

    @BeforeEach
    void setUp() {
        adminToken = ensureUserAndToken("rbac-admin@toonlira.test", "RBAC Admin", UserRole.ADMIN);
        moderatorToken = ensureUserAndToken("rbac-mod@toonlira.test", "RBAC Moderator", UserRole.MODERATOR);
        memberToken = ensureUserAndToken("rbac-member@toonlira.test", "RBAC Member", UserRole.MEMBER);
    }

    private String ensureUserAndToken(String email, String name, UserRole role) {
        User user = userRepository.findByEmail(email).orElseGet(() -> userRepository.save(
                User.builder()
                        .name(name)
                        .email(email)
                        .passwordHash(passwordEncoder.encode("SenhaForte123!"))
                        .role(role)
                        .accessTokenGeneration(UUID.randomUUID())
                        .build()
        ));
        return tokenPort.generateAccessToken(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                user.getAccessTokenGeneration()
        );
    }

    @Test
    @DisplayName("Usuário anônimo recebe 401 em todos os endpoints administrativos")
    void anonymousReceives401OnAllAdminEndpoints() throws Exception {
        for (String endpoint : ADMIN_ONLY_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized());
        }
        for (String endpoint : ADMIN_OR_MODERATOR_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":{\"pt-BR\":\"Teste\"}}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("MEMBER recebe 403 em todos os endpoints administrativos (inclusive /api/admin/news, /api/tags/admin e /api/labels/admin)")
    void memberReceives403OnAllAdminEndpoints() throws Exception {
        for (String endpoint : ADMIN_ONLY_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + memberToken))
                    .andExpect(status().isForbidden());
        }
        for (String endpoint : ADMIN_OR_MODERATOR_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + memberToken))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/tags")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":{\"pt-BR\":\"Teste\"}}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("MODERATOR acessa /api/admin/news, /api/tags/admin e /api/labels/admin, mas recebe 403 no restante de /api/admin/** e escrita de tags")
    void moderatorAllowedOnNewsAndAdminLookupsButForbiddenElsewhere() throws Exception {
        for (String endpoint : ADMIN_OR_MODERATOR_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + moderatorToken))
                    .andExpect(status().isOk());
        }
        for (String endpoint : ADMIN_ONLY_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + moderatorToken))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/tags")
                        .header("Authorization", "Bearer " + moderatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":{\"pt-BR\":\"Teste\"}}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN tem acesso autorizado (200) em toda a superfície administrativa")
    void adminHasAccessToAllAdminEndpoints() throws Exception {
        for (String endpoint : ADMIN_ONLY_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
        for (String endpoint : ADMIN_OR_MODERATOR_GET_ENDPOINTS) {
            mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
    }
}
