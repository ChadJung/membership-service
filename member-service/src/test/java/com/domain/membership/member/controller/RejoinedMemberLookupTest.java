package com.domain.membership.member.controller;

import com.domain.membership.common.type.MembershipGrade;
import com.domain.membership.member.dto.MemberSubscribeRequest;
import com.domain.membership.member.service.MemberService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class RejoinedMemberLookupTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberService memberService;

    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @DisplayName("해지 후 재가입하면 멤버십 조회는 새 멤버십을 반환한다")
    void getMembership_afterRejoin_returnsLatest() throws Exception {
        subscribe(8001L, MembershipGrade.BASIC);
        memberService.cancel(8001L);
        subscribe(8001L, MembershipGrade.PREMIUM);

        mockMvc.perform(get("/api/v1/memberships/8001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.grade").value("PREMIUM"));
    }

    @Test
    @DisplayName("재가입 후 다시 해지하면 가장 최근의 해지된 멤버십을 반환한다")
    void getMembership_afterSecondCancel_returnsLatestCancelled() throws Exception {
        subscribe(8002L, MembershipGrade.BASIC);
        memberService.cancel(8002L);
        subscribe(8002L, MembershipGrade.PREMIUM);
        memberService.cancel(8002L);

        mockMvc.perform(get("/api/v1/memberships/8002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.grade").value("PREMIUM"));
    }

    @Test
    @DisplayName("결제 서비스가 쓰는 내부 조회 API도 재가입 회원의 새 멤버십을 반환한다")
    void internalLookup_afterRejoin_returnsLatest() throws Exception {
        subscribe(8003L, MembershipGrade.BASIC);
        memberService.cancel(8003L);
        subscribe(8003L, MembershipGrade.PREMIUM);

        mockMvc.perform(get("/internal/members/8003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.grade").value("PREMIUM"));
    }

    private void subscribe(Long userId, MembershipGrade grade) {
        memberService.subscribe(userId, new MemberSubscribeRequest(grade));
    }
}
