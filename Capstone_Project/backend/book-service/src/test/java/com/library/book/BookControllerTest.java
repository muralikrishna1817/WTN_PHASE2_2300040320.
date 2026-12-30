package com.library.book;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.book.dto.BookRequest;
import com.library.book.dto.StockHoldRequest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${internal.service-token}")
    private String internalServiceToken;

    @Test
    void seededBooksAreSearchableByMember() throws Exception {
        String memberToken = createToken(3L, "alice@library.com", "MEMBER");

        mockMvc.perform(get("/api/books?size=25")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(20));

        mockMvc.perform(get("/api/books?q=Clean")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void memberCannotCreateOrDeleteBooks() throws Exception {
        String memberToken = createToken(3L, "alice@library.com", "MEMBER");

        mockMvc.perform(post("/api/books")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new BookRequest("978-9999999999", "Blocked", null, 2025, 2, 1L, List.of(1L)))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/books/1")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void librarianCanCreateAndSoftDeleteBook() throws Exception {
        String librarianToken = createToken(2L, "librarian@library.com", "LIBRARIAN");

        String response = mockMvc.perform(post("/api/books")
                        .header("Authorization", "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new BookRequest("978-1111111111", "Microservices Patterns", "Patterns", 2018, 3, 1L, List.of(1L)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableCopies").value(3))
                .andReturn().getResponse().getContentAsString();

        Long createdId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(delete("/api/books/" + createdId)
                        .header("Authorization", "Bearer " + librarianToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/books?q=Microservices Patterns")
                        .header("Authorization", "Bearer " + librarianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void internalHoldAndReleaseAreIdempotentAndProtectedByServiceToken() throws Exception {
        mockMvc.perform(post("/internal/holds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockHoldRequest("ref-unauth", 1L))))
                .andExpect(status().isUnauthorized());

        // Book 1 ("Clean Code") has 4 available copies initially
        StockHoldRequest holdReq = new StockHoldRequest("ref-idempotent-1", 1L);

        mockMvc.perform(post("/internal/holds")
                        .header("X-Service-Token", internalServiceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.availableCopies").value(3));

        // Repeat with same stockRef -> still 3 (no double deduction)
        mockMvc.perform(post("/internal/holds")
                        .header("X-Service-Token", internalServiceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(3));

        // Release twice -> restores to 4 once
        mockMvc.perform(post("/internal/holds/ref-idempotent-1/release")
                        .header("X-Service-Token", internalServiceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"))
                .andExpect(jsonPath("$.availableCopies").value(4));

        mockMvc.perform(post("/internal/holds/ref-idempotent-1/release")
                        .header("X-Service-Token", internalServiceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(4));
    }

    private String createToken(Long userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(key)
                .compact();
    }
}
