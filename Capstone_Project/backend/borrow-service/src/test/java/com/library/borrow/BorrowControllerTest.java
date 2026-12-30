package com.library.borrow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.borrow.client.ClientDtos;
import com.library.borrow.dto.IssueLoanRequest;
import com.library.borrow.dto.ReservationRequest;
import com.library.borrow.repository.LoanRepository;
import com.library.borrow.repository.ReservationRepository;
import com.library.borrow.service.RemoteServiceGateway;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BorrowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @MockitoBean
    private RemoteServiceGateway remote;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setUp() {
        reservationRepository.deleteAll();
        loanRepository.deleteAll();
    }

    @Test
    void roleAccessControlsEnforcedAcrossLoanAndReportEndpoints() throws Exception {
        String memberToken = createToken(3L, "alice@library.com", "MEMBER");
        String librarianToken = createToken(2L, "librarian@library.com", "LIBRARIAN");
        String adminToken = createToken(1L, "admin@library.com", "ADMIN");

        // Member and Admin cannot issue loans (only LIBRARIAN)
        mockMvc.perform(post("/api/loans")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new IssueLoanRequest(3L, 1L))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/loans")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new IssueLoanRequest(3L, 1L))))
                .andExpect(status().isForbidden());

        // Member cannot read all loans or reports
        mockMvc.perform(get("/api/loans")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reports/loans")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        // Librarian can issue and view reports
        when(remote.getMemberStatus(3L)).thenReturn(
                new ClientDtos.UserStatusDto(3L, "Alice", "alice@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(3L)).thenReturn(BigDecimal.ZERO);
        when(remote.getBookInfo(1L)).thenReturn(
                new ClientDtos.BookInfoDto(1L, "978-1", "Clean Code", 4, 4, true));
        when(remote.holdStock(anyString(), eq(1L))).thenReturn(
                new ClientDtos.StockHoldResponseDto("ref", 1L, "HELD", 3));

        mockMvc.perform(post("/api/loans")
                        .header("Authorization", "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new IssueLoanRequest(3L, 1L))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/loans/my")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/reports/loans")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeLoans").value(1));
    }

    @Test
    void memberCannotCancelOrRenewAnotherMembersRecords() throws Exception {
        String member3Token = createToken(3L, "alice@library.com", "MEMBER");
        String member4Token = createToken(4L, "bob@library.com", "MEMBER");

        when(remote.getBookInfo(14L)).thenReturn(
                new ClientDtos.BookInfoDto(14L, "978-DUNE", "Dune", 1, 0, true));

        String resJson = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + member3Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReservationRequest(14L))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long resId = objectMapper.readTree(resJson).get("id").asLong();

        mockMvc.perform(delete("/api/reservations/" + resId)
                        .header("Authorization", "Bearer " + member4Token))
                .andExpect(status().isForbidden());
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
