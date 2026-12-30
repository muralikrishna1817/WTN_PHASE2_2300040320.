package com.library.fine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.fine.dto.CreateFineRequest;
import com.library.fine.repository.FineRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FineControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FineRepository fineRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${internal.service-token}")
    private String internalServiceToken;

    @BeforeEach
    void setUp() {
        fineRepository.deleteAll();
    }

    @Test
    void roleAccessControlsEnforcedOnFinesAndReports() throws Exception {
        String member3Token = createToken(3L, "alice@library.com", "MEMBER");
        String member4Token = createToken(4L, "bob@library.com", "MEMBER");
        String librarianToken = createToken(2L, "librarian@library.com", "LIBRARIAN");
        String adminToken = createToken(1L, "admin@library.com", "ADMIN");

        String fineJson = mockMvc.perform(post("/internal/fines")
                        .header("X-Service-Token", internalServiceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateFineRequest(55L, 3L, "alice@library.com", "Dune", 3, new BigDecimal("15.00")))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Long fineId = objectMapper.readTree(fineJson).get("id").asLong();

        // Member 3 sees own fine; Member 4 sees 0 fines
        mockMvc.perform(get("/api/fines/my")
                        .header("Authorization", "Bearer " + member3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/fines/my")
                        .header("Authorization", "Bearer " + member4Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Member cannot list all fines, pay fines, or view reports
        mockMvc.perform(get("/api/fines")
                        .header("Authorization", "Bearer " + member3Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/fines/" + fineId + "/pay")
                        .header("Authorization", "Bearer " + member3Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reports/fines")
                        .header("Authorization", "Bearer " + member3Token))
                .andExpect(status().isForbidden());

        // Admin can read reports but only Librarian can mark fine paid
        mockMvc.perform(post("/api/fines/" + fineId + "/pay")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/fines/" + fineId + "/pay")
                        .header("Authorization", "Bearer " + librarianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(get("/api/reports/fines")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidFinesCount").value(1))
                .andExpect(jsonPath("$.totalCollectedAmount").value(15.0));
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
