package com.yuxi.ich;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.common.query.BaseQuery;
import com.yuxi.ich.security.TokenBlacklist;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 统一分页安全与参数边界测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("分页安全与边界参数测试")
class PaginationSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    private final ObjectMapper om = new ObjectMapper();
    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
        tokenBlacklist.clear();
        adminToken = login("admin");
        userToken = login("user");
    }

    @Test
    @DisplayName("P1. BaseQuery 静态工具方法正确处理 0、负数、超大值与溢出边界")
    void baseQueryNormalizationHandlesEdgeValues() {
        assertThat(BaseQuery.normalizePageNum(0)).isEqualTo(1L);
        assertThat(BaseQuery.normalizePageNum(-99)).isEqualTo(1L);
        assertThat(BaseQuery.normalizePageNum(Long.MIN_VALUE)).isEqualTo(1L);
        assertThat(BaseQuery.normalizePageNum(Long.MAX_VALUE)).isEqualTo(BaseQuery.MAX_PAGE_NUM);

        assertThat(BaseQuery.normalizePageSize(0)).isEqualTo(10L);
        assertThat(BaseQuery.normalizePageSize(-10)).isEqualTo(10L);
        assertThat(BaseQuery.normalizePageSize(1_000_000L)).isEqualTo(100L);

        long maxOffset = BaseQuery.safeOffset(Long.MAX_VALUE, 1_000_000L);
        assertThat(maxOffset).isGreaterThan(0L).isEqualTo((BaseQuery.MAX_PAGE_NUM - 1L) * 100L);
        assertThat(BaseQuery.safeOffset(0, 0)).isZero();

        assertThat(BaseQuery.normalizeLimit(0, 20, 100)).isEqualTo(20);
        assertThat(BaseQuery.normalizeLimit(-5, 20, 100)).isEqualTo(20);
        assertThat(BaseQuery.normalizeLimit(999999, 20, 100)).isEqualTo(100);
    }

    @Test
    @DisplayName("P2. 后台所有分页接口边界参数均安全且截断 pageSize<=100")
    void adminPaginationEndpointsBoundChecked() throws Exception {
        String[] adminUrls = {
                "/api/admin/banner/list",
                "/api/admin/login-log",
                "/api/admin/log",
                "/api/admin/report/list",
                "/api/admin/comment/list",
                "/api/admin/user/list",
                "/api/admin/ai/knowledge",
                "/api/admin/ai/chat/logs",
                "/api/activity/1/signups"
        };

        for (String url : adminUrls) {
            assertBoundedPage(url, adminToken);
        }

        assertThat(getJson("/api/admin/ai/chat/unresolved?limit=0", adminToken).get("code").asInt())
                .isEqualTo(200);
        assertThat(getJson("/api/admin/ai/chat/unresolved?limit=1000000", adminToken).get("code").asInt())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("P3. 前台与个人分页接口边界参数均安全且响应格式不变")
    void userAndPublicPaginationEndpointsBoundChecked() throws Exception {
        String[] userUrls = {
                "/api/ai/chat/history",
                "/api/message/list",
                "/api/user/history",
                "/api/user/favorites",
                "/api/interaction/my/favorites",
                "/api/activity/my/signups"
        };

        for (String url : userUrls) {
            assertBoundedPage(url, userToken);
        }

        assertBoundedPage("/api/interaction/comments?targetType=1&targetId=1", null);
    }

    private void assertBoundedPage(String baseUrl, String token) throws Exception {
        String sep = baseUrl.contains("?") ? "&" : "?";

        JsonNode zero = getJson(baseUrl + sep + "pageNum=0&pageSize=0", token);
        assertThat(zero.get("code").asInt()).as(baseUrl + " zero").isEqualTo(200);
        assertThat(zero.get("data").get("pageNum").asLong()).isEqualTo(1L);
        assertThat(zero.get("data").get("pageSize").asLong()).isEqualTo(10L);
        assertThat(zero.get("data").has("total")).isTrue();
        assertThat(zero.get("data").has("records")).isTrue();

        JsonNode neg = getJson(baseUrl + sep + "pageNum=-5&pageSize=-3", token);
        assertThat(neg.get("code").asInt()).as(baseUrl + " neg").isEqualTo(200);
        assertThat(neg.get("data").get("pageNum").asLong()).isEqualTo(1L);
        assertThat(neg.get("data").get("pageSize").asLong()).isEqualTo(10L);

        JsonNode huge = getJson(baseUrl + sep + "pageNum=1&pageSize=1000000", token);
        assertThat(huge.get("code").asInt()).as(baseUrl + " huge").isEqualTo(200);
        assertThat(huge.get("data").get("pageSize").asLong()).isEqualTo(100L);

        JsonNode normal = getJson(baseUrl + sep + "pageNum=1&pageSize=5", token);
        assertThat(normal.get("code").asInt()).as(baseUrl + " normal").isEqualTo(200);
        assertThat(normal.get("data").get("pageNum").asLong()).isEqualTo(1L);
        assertThat(normal.get("data").get("pageSize").asLong()).isEqualTo(5L);
    }

    private JsonNode getJson(String url, String token) throws Exception {
        var req = get(url);
        if (token != null) {
            req = req.header("Authorization", "Bearer " + token);
        }
        MvcResult r = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String username) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode b = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(b.get("code").asInt()).isEqualTo(200);
        return b.get("data").get("accessToken").asText();
    }
}