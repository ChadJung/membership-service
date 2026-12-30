package com.domain.membership.member.controller;

import com.domain.membership.member.dto.MemberSubscribeRequest;
import com.domain.membership.common.type.MembershipGrade;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@EmbeddedKafka(partitions = 1, topics = {"membership-events", "payment-events"})
class MemberControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("POST /api/v1/memberships - 멤버십 가입 API")
    void subscribe_api() throws Exception {
        MemberSubscribeRequest request = new MemberSubscribeRequest(MembershipGrade.BASIC);

        mockMvc.perform(post("/api/v1/memberships")
                        .header("X-User-Id", "100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user_id").value(100))
                .andExpect(jsonPath("$.data.grade").value("BASIC"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("GET /api/v1/memberships/{userId} - 멤버십 조회 API")
    void getMembership_api() throws Exception {
        // Subscribe first
        MemberSubscribeRequest request = new MemberSubscribeRequest(MembershipGrade.PREMIUM);
        mockMvc.perform(post("/api/v1/memberships")
                .header("X-User-Id", "200")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // Then query
        mockMvc.perform(get("/api/v1/memberships/200"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grade_display_name").value("프리미엄"));
    }

    @Test
    @DisplayName("DELETE /api/v1/memberships/{userId} - 멤버십 해지 API")
    void cancel_api() throws Exception {
        // Subscribe first
        MemberSubscribeRequest request = new MemberSubscribeRequest(MembershipGrade.BASIC);
        mockMvc.perform(post("/api/v1/memberships")
                .header("X-User-Id", "300")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // Then cancel (self-service: caller id matches the path userId)
        mockMvc.perform(delete("/api/v1/memberships/300")
                        .header("X-User-Id", "300"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("DELETE /api/v1/memberships/{userId} - 본인이 아니고 ADMIN도 아니면 403")
    void cancel_api_forbiddenForOtherUser() throws Exception {
        MemberSubscribeRequest request = new MemberSubscribeRequest(MembershipGrade.BASIC);
        mockMvc.perform(post("/api/v1/memberships")
                .header("X-User-Id", "301")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        mockMvc.perform(delete("/api/v1/memberships/301")
                        .header("X-User-Id", "999"))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("COMMON_003"));
    }
}
