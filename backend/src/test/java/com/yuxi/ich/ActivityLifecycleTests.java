package com.yuxi.ich;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.activity.entity.IchActivity;
import com.yuxi.ich.activity.mapper.IchActivityMapper;
import com.yuxi.ich.activity.service.ActivityService;
import com.yuxi.ich.common.constant.StatusConstants;
import com.yuxi.ich.security.TokenBlacklist;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 活动状态自动流转（1→2→3→4）、幂等保护、报名限制及管理员状态维护测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("活动生命周期流转与状态维护测试")
class ActivityLifecycleTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IchActivityMapper activityMapper;

    @Autowired
    private ActivityService activityService;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    private final ObjectMapper om = new ObjectMapper();
    private final List<Long> tempIds = new ArrayList<>();
    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
        tokenBlacklist.clear();
        adminToken = login("admin", "123456");
        userToken = login("user", "123456");
    }

    @AfterEach
    void cleanup() {
        for (Long id : tempIds) {
            activityMapper.deleteById(id);
        }
        tempIds.clear();
    }

    @Test
    @DisplayName("AL1. 自动流转幂等完成 1→2→3→4，且 0(待审核)/4(已结束)/5(已取消) 永不被覆盖")
    void autoTransitionIsDeterministicAndIdempotent() {
        LocalDateTime base = LocalDateTime.now().plusYears(1);
        LocalDateTime deadline = base.plusDays(1);
        LocalDateTime start = base.plusDays(2);
        LocalDateTime end = base.plusDays(3);

        // 保存演示活动原始状态以便还原，避免干扰同库其他用例
        List<IchActivity> snapshot = activityMapper.selectList(null);

        Long actId = insertActivity(StatusConstants.Activity.ENROLLING, deadline, start, end);
        Long pendingId = insertActivity(StatusConstants.Activity.PENDING, deadline, start, end);
        Long cancelledId = insertActivity(StatusConstants.Activity.CANCELLED, deadline, start, end);

        try {
            activityService.syncActivityStatusesAt(base);
            assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(1);

            activityService.syncActivityStatusesAt(deadline.plusMinutes(1));
            assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(2);

            activityService.syncActivityStatusesAt(start.plusMinutes(1));
            assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(3);

            activityService.syncActivityStatusesAt(end.plusMinutes(1));
            assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(4);

            int secondRun = activityService.syncActivityStatusesAt(end.plusDays(1));
            assertThat(secondRun).isZero();
            assertThat(activityMapper.selectById(pendingId).getStatus()).isEqualTo(0);
            assertThat(activityMapper.selectById(cancelledId).getStatus()).isEqualTo(5);
        } finally {
            for (IchActivity orig : snapshot) {
                IchActivity cur = activityMapper.selectById(orig.getId());
                if (cur != null && !orig.getStatus().equals(cur.getStatus())) {
                    IchActivity restore = new IchActivity();
                    restore.setId(orig.getId());
                    restore.setStatus(orig.getStatus());
                    restore.setVersion(cur.getVersion());
                    activityMapper.updateById(restore);
                }
            }
        }
    }

    @Test
    @DisplayName("AL2. 状态 2/3/4/5 均禁止继续报名（409），但 2/3/4 在公开详情可见且排除出 onlyOpen")
    void nonEnrollingStatusesBlockSignupAndRespectVisibility() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        Long closedId = insertActivity(2, now.minusHours(1), now.plusDays(2), now.plusDays(3));
        Long ongoingId = insertActivity(3, now.minusDays(2), now.minusHours(1), now.plusDays(1));
        Long endedId = insertActivity(4, now.minusDays(3), now.minusDays(2), now.minusHours(1));
        Long cancelledId = insertActivity(5, now.plusDays(1), now.plusDays(2), now.plusDays(3));

        for (Long id : List.of(closedId, ongoingId, endedId, cancelledId)) {
            JsonNode signup = call("POST", "/api/activity/" + id + "/signup", userToken, "{}");
            assertThat(signup.get("code").asInt()).as("activity " + id).isEqualTo(409);
        }

        assertThat(call("GET", "/api/activity/" + closedId, null, null).get("code").asInt()).isEqualTo(200);
        assertThat(call("GET", "/api/activity/" + ongoingId, null, null).get("code").asInt()).isEqualTo(200);
        assertThat(call("GET", "/api/activity/" + endedId, null, null).get("code").asInt()).isEqualTo(200);
        assertThat(call("GET", "/api/activity/" + cancelledId, null, null).get("code").asInt()).isEqualTo(404);

        JsonNode openList = call("GET", "/api/activity/list?onlyOpen=true&pageSize=100", null, null);
        assertThat(openList.get("code").asInt()).isEqualTo(200);
        for (JsonNode n : openList.get("data").get("records")) {
            assertThat(n.get("status").asInt()).isEqualTo(1);
            assertThat(n.get("id").asLong()).isNotIn(closedId, ongoingId, endedId, cancelledId);
        }
    }

    @Test
    @DisplayName("AL3. 管理员可手动变更已发布活动状态，拒绝直接变更待审核/恢复已取消/普通用户越权")
    void adminManualStatusManagementEnforcesRules() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        Long actId = insertActivity(1, now.plusDays(1), now.plusDays(2), now.plusDays(3));
        Long pendingId = insertActivity(0, now.plusDays(1), now.plusDays(2), now.plusDays(3));

        assertThat(call("PUT", "/api/activity/" + actId + "/status?status=2", userToken, null)
                .get("code").asInt()).isEqualTo(403);

        assertThat(call("PUT", "/api/activity/" + actId + "/status?status=2", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(2);

        assertThat(call("PUT", "/api/activity/" + actId + "/status?status=3", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(3);

        assertThat(call("PUT", "/api/activity/" + actId + "/status?status=4", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(4);

        assertThat(call("PUT", "/api/activity/" + actId + "/status?status=5&remark=测试取消", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(activityMapper.selectById(actId).getStatus()).isEqualTo(5);

        assertThat(call("PUT", "/api/activity/" + actId + "/status?status=1", adminToken, null)
                .get("code").asInt()).isEqualTo(409);

        assertThat(call("PUT", "/api/activity/" + pendingId + "/status?status=2", adminToken, null)
                .get("code").asInt()).isEqualTo(409);

        assertThat(call("PUT", "/api/activity/" + pendingId + "/status?status=9", adminToken, null)
                .get("code").asInt()).isEqualTo(400);
    }

    private Long insertActivity(int status, LocalDateTime deadline, LocalDateTime start, LocalDateTime end) {
        IchActivity a = new IchActivity();
        a.setTitle("生命周期测试活动-" + status + "-" + System.nanoTime());
        a.setActivityType(1);
        a.setStartTime(start);
        a.setEndTime(end);
        a.setSignupDeadline(deadline);
        a.setAddress("测试场馆");
        a.setQuota(20);
        a.setSigned(0);
        a.setVersion(0);
        a.setStatus(status);
        activityMapper.insert(a);
        tempIds.add(a.getId());
        return a.getId();
    }

    private JsonNode call(String method, String url, String token, String body) throws Exception {
        var req = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            default -> get(url);
        };
        if (token != null) {
            req = req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req = req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        MvcResult r = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String username, String password) throws Exception {
        JsonNode b = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
        assertThat(b.get("code").asInt()).isEqualTo(200);
        return b.get("data").get("accessToken").asText();
    }
}