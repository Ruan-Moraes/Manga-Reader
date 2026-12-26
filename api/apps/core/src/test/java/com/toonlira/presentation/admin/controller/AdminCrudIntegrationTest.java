package com.toonlira.presentation.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.infrastructure.persistence.mongo.MongoTestContainerConfig;

/**
 * Testes de integração ponta a ponta (HTTP → Spring Security → Controller →
 * Use Case → H2/PostgreSQL + MongoDB Testcontainer) para os fluxos CRUD
 * principais do painel administrativo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MongoTestContainerConfig.class)
@DisplayName("Admin CRUD — Integração E2E")
@Tag("testcontainers")
class AdminCrudIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepositoryPort userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenPort tokenPort;

    private String adminToken;
    private String moderatorToken;

    @BeforeEach
    void setUp() {
        adminToken = ensureUserAndToken("crud-admin@toonlira.test", "CRUD Admin", UserRole.ADMIN);
        moderatorToken = ensureUserAndToken("crud-mod@toonlira.test", "CRUD Moderator", UserRole.MODERATOR);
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

    private JsonNode dataOf(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }

    @Test
    @DisplayName("Usuários: listar, detalhar, alterar role, verificar, banir (revogando JWT) e desbanir")
    void adminUserLifecycle() throws Exception {
        String email = "target-" + UUID.randomUUID() + "@toonlira.test";
        User target = userRepository.save(User.builder()
                .name("Alvo Teste")
                .email(email)
                .passwordHash(passwordEncoder.encode("Senha123!"))
                .role(UserRole.MEMBER)
                .accessTokenGeneration(UUID.randomUUID())
                .build());
        String targetToken = tokenPort.generateAccessToken(
                target.getId(), target.getEmail(), target.getRole().name(), target.getAccessTokenGeneration());

        mockMvc.perform(get("/api/admin/users")
                        .param("search", email)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].email").value(email));

        mockMvc.perform(get("/api/admin/users/{id}", target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("MEMBER"));

        mockMvc.perform(patch("/api/admin/users/{id}/role", target.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"MODERATOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("MODERATOR"));

        mockMvc.perform(patch("/api/admin/users/{id}/verified", target.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verified\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verified").value(true));

        mockMvc.perform(post("/api/admin/users/{id}/ban", target.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Spam no fórum\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.banned").value(true));

        // Token anterior do usuário banido deve ser revogado imediatamente
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/admin/users/{id}/ban", target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.banned").value(false));
    }

    @Test
    @DisplayName("Catálogo relacional: CRUD completo de Autor, Editora, Loja e Tag")
    void relationalCatalogCrud() throws Exception {
        // 1. Autor
        MvcResult authorCreated = mockMvc.perform(post("/api/admin/authors")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Autor Integração\",\"nationality\":\"JP\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long authorId = dataOf(authorCreated).get("id").asLong();

        mockMvc.perform(put("/api/admin/authors/{id}", authorId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Autor Editado\",\"nationality\":\"BR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Autor Editado"));

        mockMvc.perform(delete("/api/admin/authors/{id}", authorId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // 2. Editora
        MvcResult pubCreated = mockMvc.perform(post("/api/admin/publishers")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Editora Integração\",\"country\":\"JP\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long pubId = dataOf(pubCreated).get("id").asLong();

        mockMvc.perform(put("/api/admin/publishers/{id}", pubId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Editora Editada\",\"country\":\"BR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Editora Editada"));

        mockMvc.perform(delete("/api/admin/publishers/{id}", pubId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // 3. Loja
        MvcResult storeCreated = mockMvc.perform(post("/api/admin/stores")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": {"pt-BR": "Loja Integração"},
                                  "website": "https://loja.toonlira.test",
                                  "status": "ACTIVE",
                                  "displayOrder": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String storeId = dataOf(storeCreated).get("id").asText();

        mockMvc.perform(get("/api/admin/stores/{id}", storeId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name['pt-BR']").value("Loja Integração"));

        mockMvc.perform(put("/api/admin/stores/{id}", storeId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": {"pt-BR": "Loja Editada"},
                                  "website": "https://loja-editada.toonlira.test",
                                  "status": "INACTIVE",
                                  "displayOrder": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(delete("/api/admin/stores/{id}", storeId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // 4. Tag
        String tagName = "TagInt-" + UUID.randomUUID().toString().substring(0, 6);
        MvcResult tagCreated = mockMvc.perform(post("/api/tags")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":{\"pt-BR\":\"" + tagName + "\",\"en-US\":\"" + tagName + " EN\"}}"))
                .andExpect(status().isCreated())
                .andReturn();
        long tagId = dataOf(tagCreated).get("value").asLong();

        mockMvc.perform(get("/api/tags/admin/{id}", tagId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label['en-US']").value(tagName + " EN"));

        mockMvc.perform(put("/api/tags/{id}", tagId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":{\"pt-BR\":\"" + tagName + " Editada\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label").value(tagName + " Editada"));

        mockMvc.perform(delete("/api/tags/{id}", tagId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Editorial MongoDB: ciclo de vida completo de Notícias (incl. MODERATOR) e Eventos")
    void newsAndEventsLifecycle() throws Exception {
        // Notícia criada e publicada por MODERATOR
        MvcResult newsCreated = mockMvc.perform(post("/api/admin/news")
                        .header("Authorization", "Bearer " + moderatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": {"pt-BR": "Notícia Integração"},
                                  "subtitle": {"pt-BR": "Subtítulo"},
                                  "excerpt": {"pt-BR": "Resumo"},
                                  "category": "PRINCIPAIS",
                                  "readTime": 3,
                                  "isExclusive": false,
                                  "isFeatured": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String newsId = dataOf(newsCreated).get("id").asText();

        mockMvc.perform(patch("/api/admin/news/{id}", newsId)
                        .header("Authorization", "Bearer " + moderatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":{\"pt-BR\":\"Notícia Editada\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title['pt-BR']").value("Notícia Editada"));

        mockMvc.perform(post("/api/admin/news/{id}/publish", newsId)
                        .header("Authorization", "Bearer " + moderatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        mockMvc.perform(post("/api/admin/news/{id}/unpublish", newsId)
                        .header("Authorization", "Bearer " + moderatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNPUBLISHED"));

        mockMvc.perform(delete("/api/admin/news/{id}", newsId)
                        .header("Authorization", "Bearer " + moderatorToken))
                .andExpect(status().isNoContent());

        // Evento CRUD por ADMIN
        MvcResult eventCreated = mockMvc.perform(post("/api/admin/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": {"pt-BR": "Evento Integração"},
                                  "subtitle": {"pt-BR": "Sub"},
                                  "description": {"pt-BR": "Descrição do evento"},
                                  "status": "COMING_SOON",
                                  "timeline": "UPCOMING",
                                  "type": "CONVENCAO",
                                  "startDate": "2027-05-01T10:00:00",
                                  "endDate": "2027-05-02T18:00:00"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String eventId = dataOf(eventCreated).get("id").asText();

        mockMvc.perform(patch("/api/admin/events/{id}", eventId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":{\"pt-BR\":\"Evento Editado\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title['pt-BR']").value("Evento Editado"));

        mockMvc.perform(delete("/api/admin/events/{id}", eventId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Obras & Capítulos: criar obra, criar capítulo, gerir páginas, duplicar e excluir")
    void titleAndChapterPagesLifecycle() throws Exception {
        MvcResult titleCreated = mockMvc.perform(post("/api/admin/titles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": {"pt-BR": "Obra Integração"},
                                  "synopsis": {"pt-BR": "Sinopse de teste"},
                                  "type": "MANGA",
                                  "status": "ONGOING",
                                  "genres": [],
                                  "adult": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String titleId = dataOf(titleCreated).get("id").asText();

        MvcResult chapterCreated = mockMvc.perform(post("/api/admin/chapters")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titleId": "%s",
                                  "title": "Capítulo 1",
                                  "number": "1",
                                  "displayOrder": 1,
                                  "status": "DRAFT",
                                  "contentLanguage": "pt-BR"
                                }
                                """.formatted(titleId)))
                .andExpect(status().isOk())
                .andReturn();
        String chapterId = dataOf(chapterCreated).get("id").asText();

        MvcResult pagesAdded = mockMvc.perform(post("/api/admin/chapters/{id}/pages", chapterId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pages": [
                                    {
                                      "originalFilename": "01.webp",
                                      "imageUrl": "https://cdn.toonlira.test/01.webp",
                                      "width": 800,
                                      "height": 1200,
                                      "fileSize": 1024,
                                      "format": "webp"
                                    },
                                    {
                                      "originalFilename": "02.webp",
                                      "imageUrl": "https://cdn.toonlira.test/02.webp",
                                      "width": 800,
                                      "height": 1200,
                                      "fileSize": 1024,
                                      "format": "webp"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagesCount").value(2))
                .andReturn();
        JsonNode pages = dataOf(pagesAdded).get("pages");
        String p1 = pages.get(0).get("id").asText();
        String p2 = pages.get(1).get("id").asText();

        mockMvc.perform(post("/api/admin/chapters/{id}/pages/reorder", chapterId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderedIds\":[\"" + p2 + "\",\"" + p1 + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pages[0].id").value(p2));

        mockMvc.perform(delete("/api/admin/chapters/{id}/pages/{pageId}", chapterId, p1)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagesCount").value(1));

        MvcResult duplicated = mockMvc.perform(post("/api/admin/chapters/{id}/duplicate", chapterId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        String dupId = dataOf(duplicated).get("id").asText();
        assertThat(dupId).isNotEqualTo(chapterId);

        mockMvc.perform(delete("/api/admin/chapters/{id}", chapterId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/admin/chapters/{id}", dupId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/admin/titles/{id}", titleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Monetização: criar/editar plano, conceder assinatura, consultar audit log e revogar")
    void subscriptionPlansAndGrantRevokeLifecycle() throws Exception {
        User subscriber = userRepository.save(User.builder()
                .name("Assinante Teste")
                .email("sub-" + UUID.randomUUID() + "@toonlira.test")
                .passwordHash(passwordEncoder.encode("Senha123!"))
                .role(UserRole.MEMBER)
                .accessTokenGeneration(UUID.randomUUID())
                .build());

        MvcResult planCreated = mockMvc.perform(post("/api/admin/subscriptions/plans")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": "MONTHLY",
                                  "priceInCents": 1990,
                                  "description": {"pt-BR": "Plano Integração"},
                                  "features": {"pt-BR": ["Sem anúncios"]}
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String planId = dataOf(planCreated).get("id").asText();

        mockMvc.perform(patch("/api/admin/subscriptions/plans/{id}", planId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priceInCents\":2490,\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.priceInCents").value(2490));

        MvcResult granted = mockMvc.perform(post("/api/admin/subscriptions/grant")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + subscriber.getId() + "\",\"planId\":\"" + planId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn();
        String subId = dataOf(granted).get("id").asText();

        mockMvc.perform(get("/api/admin/subscriptions/{id}/logs", subId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].action").value("GRANTED"));

        mockMvc.perform(post("/api/admin/subscriptions/{id}/revoke", subId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }
}
