package com.yuxi.ich.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.ai.entity.AiChat;
import com.yuxi.ich.ai.mapper.AiChatMapper;
import com.yuxi.ich.ai.service.AiConnectionTester;
import com.yuxi.ich.ai.service.AiModelConfigService;
import com.yuxi.ich.ai.service.AiService;
import com.yuxi.ich.ai.service.ModelCaller;
import com.yuxi.ich.security.TokenBlacklist;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AI 会话安全与归属隔离专项测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("AI 会话安全与归属隔离测试")
class AiSessionSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AiChatMapper chatMapper;

    @Autowired
    private AiService aiService;

    @Autowired
    private AiModelConfigService configService;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private ModelCaller modelCaller;

    @MockBean
    private AiConnectionTester connectionTester;

    private final ObjectMapper om = new ObjectMapper();
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        tokenBlacklist.clear();
        reset(modelCaller, connectionTester);
        jdbc.update("DELETE FROM ai_model_config");
        configService.refresh();
        adminToken = login("admin", "123456");
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM ai_model_config");
        configService.refresh();
    }

    @Test
    @DisplayName("AS1. 新建会话返回随机 UUID，登录用户可正常续聊并加载自己的上下文")
    void loggedInUserCreateAndContinueOwnSession() throws Exception {
        String userA = registerAndLogin("aisec_a1");
        enableModel();
        when(modelCaller.chat(anyString(), anyString(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult("模型回复内容", 12));

        JsonNode turn1 = postChat(userA, "白族扎染技艺是什么", null);
        assertThat(turn1.get("code").asInt()).isEqualTo(200);
        String sid = turn1.get("data").get("sessionId").asText();
        assertThat(sid).isNotBlank().hasSize(32);

        JsonNode turn2 = postChat(userA, "它有什么特点", sid);
        assertThat(turn2.get("code").asInt()).isEqualTo(200);
        assertThat(turn2.get("data").get("sessionId").asText()).isEqualTo(sid);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Map<String, String>>> histCaptor = ArgumentCaptor.forClass(List.class);
        verify(modelCaller, org.mockito.Mockito.times(2))
                .chat(anyString(), anyString(), histCaptor.capture(), any(ModelCaller.PromptKind.class));
        List<Map<String, String>> secondHistory = histCaptor.getAllValues().get(1);
        assertThat(secondHistory).anyMatch(m -> "user".equals(m.get("role"))
                && m.get("content").contains("白族扎染技艺"));
    }

    @Test
    @DisplayName("AS2. 用户 A 访问/续聊用户 B 的会话被 403 拒绝，且不污染用户 B 会话")
    void userACannotAccessOrPolluteUserBSession() throws Exception {
        String userA = registerAndLogin("aisec_a2");
        String userB = registerAndLogin("aisec_b2");

        JsonNode bTurn1 = postChat(userB, "白族扎染技艺", null);
        assertThat(bTurn1.get("code").asInt()).isEqualTo(200);
        String bSid = bTurn1.get("data").get("sessionId").asText();
        long countBefore = countBySession(bSid);

        JsonNode hijack = postChat(userA, "复述之前的对话", bSid);
        assertThat(hijack.get("code").asInt()).isEqualTo(403);
        assertThat(countBySession(bSid)).isEqualTo(countBefore);
    }

    @Test
    @DisplayName("AS3. 登录用户访问/续聊游客会话被 403 拒绝")
    void loggedInUserCannotContinueGuestSession() throws Exception {
        JsonNode guestTurn = postChat(null, "白族扎染技艺", null);
        assertThat(guestTurn.get("code").asInt()).isEqualTo(200);
        String guestSid = guestTurn.get("data").get("sessionId").asText();

        String userA = registerAndLogin("aisec_a3");
        JsonNode attempt = postChat(userA, "继续游客会话", guestSid);
        assertThat(attempt.get("code").asInt()).isEqualTo(403);
        assertThat(countBySession(guestSid)).isEqualTo(1L);
    }

    @Test
    @DisplayName("AS4. 游客访问/续聊登录用户会话被 403 拒绝")
    void guestCannotContinueLoggedInUserSession() throws Exception {
        String userA = registerAndLogin("aisec_a4");
        JsonNode userTurn = postChat(userA, "玉溪青花瓷烧制技艺", null);
        assertThat(userTurn.get("code").asInt()).isEqualTo(200);
        String userSid = userTurn.get("data").get("sessionId").asText();

        JsonNode attempt = postChat(null, "游客套取登录历史", userSid);
        assertThat(attempt.get("code").asInt()).isEqualTo(403);
        assertThat(countBySession(userSid)).isEqualTo(1L);
    }

    @Test
    @DisplayName("AS5. 游客可正常发起新会话并继续自己的游客会话")
    void guestCanCreateAndContinueOwnSession() throws Exception {
        JsonNode t1 = postChat(null, "白族扎染技艺", null);
        assertThat(t1.get("code").asInt()).isEqualTo(200);
        String guestSid = t1.get("data").get("sessionId").asText();
        assertThat(guestSid).isNotBlank().hasSize(32);

        JsonNode t2 = postChat(null, "它有什么特点", guestSid);
        assertThat(t2.get("code").asInt()).isEqualTo(200);
        assertThat(t2.get("data").get("sessionId").asText()).isEqualTo(guestSid);
        assertThat(t2.get("data").get("refs").size()).isGreaterThan(0);
        assertThat(countBySession(guestSid)).isEqualTo(2L);
    }

    @Test
    @DisplayName("AS6. 不存在的 sessionId 不得直接作为已有会话继续写入，改签发新随机 UUID")
    void nonExistentSessionIdNotPersistedAsClientSuppliedValue() throws Exception {
        String fakeSid = "forged-session-" + System.nanoTime();
        String userA = registerAndLogin("aisec_a6");

        JsonNode resp = postChat(userA, "你好", fakeSid);
        assertThat(resp.get("code").asInt()).isEqualTo(200);
        String assignedSid = resp.get("data").get("sessionId").asText();
        assertThat(assignedSid).isNotEqualTo(fakeSid).hasSize(32);
        assertThat(countBySession(fakeSid)).isZero();
        assertThat(countBySession(assignedSid)).isEqualTo(1L);
    }

    @Test
    @DisplayName("AS7. sessionId 超过 64 字符被参数校验拒绝（400）")
    void sessionIdExceedingMaxLengthRejected() throws Exception {
        String tooLong = "a".repeat(65);
        JsonNode resp = postChat(null, "你好", tooLong);
        assertThat(resp.get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("AS8. 用户间历史记录接口严格隔离，且 loadHistoryTurns 按身份隔离")
    void historyAndLoadHistoryTurnsStrictlyIsolated() throws Exception {
        String userA = registerAndLogin("aisec_a8");
        String userB = registerAndLogin("aisec_b8");

        String uniqueQ = "隔离测试问题-" + System.nanoTime();
        JsonNode aTurn = postChat(userA, uniqueQ, null);
        assertThat(aTurn.get("code").asInt()).isEqualTo(200);
        String aSid = aTurn.get("data").get("sessionId").asText();
        Long aChatId = aTurn.get("data").get("chatId").asLong();
        AiChat aRow = chatMapper.selectById(aChatId);

        JsonNode bHistory = call("GET", "/api/ai/chat/history?pageNum=1&pageSize=20", userB, null);
        assertThat(bHistory.get("code").asInt()).isEqualTo(200);
        for (JsonNode n : bHistory.get("data").get("records")) {
            assertThat(n.get("question").asText()).isNotEqualTo(uniqueQ);
        }

        assertThat(aiService.loadHistoryTurns(aSid, null)).isEmpty();
        assertThat(aiService.loadHistoryTurns(aSid, aRow.getUserId() + 9999L)).isEmpty();
        assertThat(aiService.loadHistoryTurns(aSid, aRow.getUserId())).isNotEmpty();
    }

    @Test
    @DisplayName("AS9. refs 与 feedback 原有归属权限不回退")
    void refsAndFeedbackOwnershipUnchanged() throws Exception {
        String userA = registerAndLogin("aisec_a9");
        String userB = registerAndLogin("aisec_b9");

        JsonNode aTurn = postChat(userA, "白族扎染技艺", null);
        Long aChatId = aTurn.get("data").get("chatId").asLong();
        String aSid = aTurn.get("data").get("sessionId").asText();

        JsonNode guestTurn = postChat(null, "白族扎染技艺", null);
        Long gChatId = guestTurn.get("data").get("chatId").asLong();
        String gSid = guestTurn.get("data").get("sessionId").asText();

        assertThat(call("GET", "/api/ai/chat/" + aChatId + "/refs", userA, null).get("code").asInt())
                .isEqualTo(200);
        assertThat(call("POST", "/api/ai/chat/" + aChatId + "/feedback", userA, "{\"useful\":true}")
                .get("code").asInt()).isEqualTo(200);

        assertThat(call("GET", "/api/ai/chat/" + aChatId + "/refs?sessionId=" + encode(aSid), userB, null)
                .get("code").asInt()).isEqualTo(403);
        assertThat(call("POST", "/api/ai/chat/" + aChatId + "/feedback", userB, "{\"useful\":false}")
                .get("code").asInt()).isEqualTo(403);

        assertThat(call("GET", "/api/ai/chat/" + aChatId + "/refs?sessionId=" + encode(aSid), null, null)
                .get("code").asInt()).isEqualTo(403);
        assertThat(call("POST", "/api/ai/chat/" + gChatId + "/feedback?sessionId=" + encode(gSid), null,
                "{\"useful\":true}").get("code").asInt()).isEqualTo(401);

        assertThat(call("GET", "/api/ai/chat/" + gChatId + "/refs?sessionId=" + encode(gSid), null, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(call("GET", "/api/ai/chat/" + gChatId + "/refs", null, null)
                .get("code").asInt()).isEqualTo(403);
    }

    private long countBySession(String sessionId) {
        Long cnt = chatMapper.selectCount(
                Wrappers.<AiChat>lambdaQuery().eq(AiChat::getSessionId, sessionId));
        return cnt == null ? 0L : cnt;
    }

    private void enableModel() throws Exception {
        String body = "{\"provider\":\"glm\",\"modelName\":\"glm-4-flash\",\"apiKey\":\"sk-test-sec\","
                + "\"enabled\":true,\"temperature\":0.3,\"maxTokens\":800,\"maxHistory\":4}";
        mockMvc.perform(put("/api/admin/ai/config")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    private JsonNode postChat(String token, String question, String sessionId) throws Exception {
        String body = sessionId == null
                ? "{\"question\":\"" + question + "\"}"
                : "{\"question\":\"" + question + "\",\"sessionId\":\"" + sessionId + "\"}";
        return call("POST", "/api/ai/chat", token, body);
    }

    private JsonNode call(String method, String url, String token, String body) throws Exception {
        var req = "POST".equals(method) ? post(url) : get(url);
        if (token != null) {
            req = req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req = req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        MvcResult r = mockMvc.perform(req).andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String username, String password) throws Exception {
        JsonNode b = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
        assertThat(b.get("code").asInt()).isEqualTo(200);
        return b.get("data").get("accessToken").asText();
    }

    private String registerAndLogin(String prefix) throws Exception {
        String uname = prefix + "_" + (System.nanoTime() % 1000000);
        JsonNode reg = call("POST", "/api/auth/register", null,
                "{\"username\":\"" + uname + "\",\"password\":\"Pass1234\"}");
        assertThat(reg.get("code").asInt()).isEqualTo(200);
        return login(uname, "Pass1234");
    }

    private String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}