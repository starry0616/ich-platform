package com.yuxi.ich.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.ai.service.AiConnectionTester;
import com.yuxi.ich.ai.service.AiModelConfigService;
import com.yuxi.ich.ai.service.ModelCaller;
import com.yuxi.ich.security.TokenBlacklist;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * AI 问答多通道链路集成测试：非遗命中、通识未命中、事实性兜底、模型不可用降级、
 * 离线模板、日常寒暄、平台资料命中 / 未命中、多轮指代追问。外部模型调用以 MockBean 隔离。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("AI 问答：多通道与降级")
class AiChatChannelTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    @Autowired
    private AiModelConfigService configService;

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
        when(connectionTester.test(any(), any(), any()))
                .thenReturn(com.yuxi.ich.ai.dto.ConnectionTestResult.of(
                        true, AiConnectionTester.SUCCESS, 200, "连接成功", 88L, "glm-4-flash"));
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"123456\"}")).andReturn();
        adminToken = om.readTree(login.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("data").get("accessToken").asText();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM ai_model_config");
        configService.refresh();
        tokenBlacklist.clear();
    }

    @Test
    @DisplayName("T1. 非遗命中：模型结合资料作答，带来源，通道 MODEL，域 KB")
    void knowledgeHitUsesModelWithContext() throws Exception {
        enableModel();
        when(modelCaller.chat(any(), any(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult("依据资料整理的扎染回答", 12));

        JsonNode data = chat("白族扎染技艺").get("data");
        assertThat(data.get("hit").asBoolean()).isTrue();
        assertThat(data.get("sourceMode").asText()).isEqualTo("MODEL");
        assertThat(data.get("domain").asText()).isEqualTo("KB");
        assertThat(data.get("general").asBoolean()).isFalse();
        assertThat(data.get("refs").isArray()).isTrue();
        assertThat(data.get("refs").size()).isGreaterThan(0);
    }

    @Test
    @DisplayName("T2. 通识未命中：模型通用知识作答，无来源卡片，通道 MODEL_GENERAL，域 GENERAL")
    void generalMissUsesGeneralModel() throws Exception {
        enableModel();
        when(modelCaller.chat(any(), any(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult("通识层面的传统工艺解释", 9));

        JsonNode data = chat("传统工艺一般是怎么传承下去的").get("data");
        assertThat(data.get("hit").asBoolean()).isFalse();
        assertThat(data.get("sourceMode").asText()).isEqualTo("MODEL_GENERAL");
        assertThat(data.get("domain").asText()).isEqualTo("GENERAL");
        assertThat(data.get("general").asBoolean()).isTrue();
        assertThat(data.get("refs").size()).isZero();
        assertThat(data.get("answer").asText()).contains("模型通识回答");
    }

    @Test
    @DisplayName("T3. 事实性未命中：不调用模型，资料不足兜底，通道 NONE")
    void factualMissDoesNotCallModel() throws Exception {
        enableModel();

        JsonNode data = chat("下个月在大理有什么非遗展演活动").get("data");
        assertThat(data.get("hit").asBoolean()).isFalse();
        assertThat(data.get("sourceMode").asText()).isEqualTo("NONE");
        assertThat(data.get("general").asBoolean()).isFalse();
        assertThat(data.get("refs").size()).isZero();
        verifyNoModelCall();
    }

    @Test
    @DisplayName("T4. 通识问题但模型不可用：降级资料不足兜底，通道 NONE")
    void generalMissWhenModelUnavailableFallsBackToNone() throws Exception {
        enableModel();
        when(modelCaller.chat(any(), any(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult(null, 0));

        JsonNode data = chat("传统工艺一般是怎么传承下去的").get("data");
        assertThat(data.get("sourceMode").asText()).isEqualTo("NONE");
        assertThat(data.get("general").asBoolean()).isFalse();
        assertThat(data.get("answer").asText()).contains("暂未收录");
        assertThat(data.get("refs").size()).isZero();
    }

    @Test
    @DisplayName("T5. 离线模式命中：走知识库离线模板，通道 TEMPLATE，域 KB")
    void offlineHitUsesTemplate() throws Exception {
        JsonNode data = chat("白族扎染技艺").get("data");
        assertThat(data.get("hit").asBoolean()).isTrue();
        assertThat(data.get("sourceMode").asText()).isEqualTo("TEMPLATE");
        assertThat(data.get("domain").asText()).isEqualTo("KB");
        assertThat(data.get("general").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("T6. 日常寒暄：直接走助手对话，通道 MODEL_GENERAL，域 CHAT，无来源")
    void smallTalkGoesToChatModel() throws Exception {
        enableModel();
        when(modelCaller.chat(any(), any(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult("你好，我是平台智能助手", 5));

        JsonNode data = chat("你好，你是谁").get("data");
        assertThat(data.get("sourceMode").asText()).isEqualTo("MODEL_GENERAL");
        assertThat(data.get("domain").asText()).isEqualTo("CHAT");
        assertThat(data.get("general").asBoolean()).isTrue();
        assertThat(data.get("refs").size()).isZero();
    }

    @Test
    @DisplayName("T7. 平台问题命中平台资料：模型结合平台资料作答，通道 MODEL，域 PLATFORM")
    void platformHitUsesPlatformModel() throws Exception {
        enableModel();
        when(modelCaller.chat(any(), any(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult("本平台提供项目、传承人、资讯、活动等栏目", 10));

        JsonNode data = chat("这个平台有什么功能").get("data");
        assertThat(data.get("hit").asBoolean()).isTrue();
        assertThat(data.get("sourceMode").asText()).isEqualTo("MODEL");
        assertThat(data.get("domain").asText()).isEqualTo("PLATFORM");
        assertThat(data.get("refs").size()).isGreaterThan(0);
    }

    @Test
    @DisplayName("T8. 平台问题未命中平台资料：不凭模型臆造，通道 NONE，不调用模型")
    void platformMissFallsBackWithoutModel() throws Exception {
        enableModel();

        JsonNode data = chat("如何在平台上发起一场线上直播").get("data");
        assertThat(data.get("sourceMode").asText()).isEqualTo("NONE");
        assertThat(data.get("domain").asText()).isEqualTo("PLATFORM");
        assertThat(data.get("refs").size()).isZero();
        verifyNoModelCall();
    }

    @Test
    @DisplayName("T9. 离线平台命中：走平台资料离线模板，通道 TEMPLATE，域 PLATFORM")
    void offlinePlatformHitUsesTemplate() throws Exception {
        JsonNode data = chat("管理员可以做什么").get("data");
        assertThat(data.get("hit").asBoolean()).isTrue();
        assertThat(data.get("sourceMode").asText()).isEqualTo("TEMPLATE");
        assertThat(data.get("domain").asText()).isEqualTo("PLATFORM");
    }

    @Test
    @DisplayName("T10. 多轮指代追问：第二轮“它有什么特点”结合上一轮项目检索，不兜底")
    void followUpPronounUsesHistoryContext() throws Exception {
        enableModel();
        when(modelCaller.chat(any(), any(), any(), any(ModelCaller.PromptKind.class)))
                .thenReturn(new ModelCaller.ModelResult("结合资料的第二轮回答", 8));

        String sid = chat("白族扎染技艺").get("data").get("sessionId").asText();
        JsonNode data = chat("它有什么特点", sid).get("data");
        assertThat(data.get("sourceMode").asText()).isNotBlank();
        assertThat(data.get("refs").size()).isGreaterThan(0);
    }

    @Test
    @DisplayName("T11. 离线模式下身份 / 能力问题走本地模板，域 CHAT，不返回知识库未收录")
    void offlineSmallTalkUsesLocalTemplateWithoutKnowledgeFallback() throws Exception {
        JsonNode identity = chat("你是谁？").get("data");
        assertThat(identity.get("domain").asText()).isEqualTo("CHAT");
        assertThat(identity.get("general").asBoolean()).isTrue();
        assertThat(identity.get("refs").size()).isZero();
        assertThat(identity.get("answer").asText()).doesNotContain("暂未收录");

        JsonNode ability = chat("你可以帮助我做什么？").get("data");
        assertThat(ability.get("domain").asText()).isEqualTo("CHAT");
        assertThat(ability.get("general").asBoolean()).isTrue();
        assertThat(ability.get("refs").size()).isZero();
        assertThat(ability.get("answer").asText()).doesNotContain("暂未收录");
        assertThat(ability.get("answer").asText()).contains("非遗");

        JsonNode thanks = chat("谢谢你的帮助。").get("data");
        assertThat(thanks.get("domain").asText()).isEqualTo("CHAT");
        assertThat(thanks.get("general").asBoolean()).isTrue();
        assertThat(thanks.get("refs").size()).isZero();
        assertThat(thanks.get("answer").asText()).doesNotContain("暂未收录");
        assertThat(thanks.get("answer").asText()).contains("不客气");
    }

    private void verifyNoModelCall() {
        verify(modelCaller, never()).chat(any(), any(), any());
        verify(modelCaller, never()).chat(any(), any(), any(), anyBoolean());
        verify(modelCaller, never()).chat(any(), any(), any(), any(ModelCaller.PromptKind.class));
    }

    private void enableModel() throws Exception {
        String body = "{\"provider\":\"glm\",\"modelName\":\"glm-4-flash\",\"apiKey\":\"sk-test-key\","
                + "\"enabled\":true,\"temperature\":0.3,\"maxTokens\":800,\"maxHistory\":4}";
        mockMvc.perform(put("/api/admin/ai/config")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private JsonNode chat(String question) throws Exception {
        return chat(question, null);
    }

    private JsonNode chat(String question, String sessionId) throws Exception {
        String body = sessionId == null
                ? "{\"question\":\"" + question + "\"}"
                : "{\"question\":\"" + question + "\",\"sessionId\":\"" + sessionId + "\"}";
        MvcResult result = mockMvc.perform(post("/api/ai/chat")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        return om.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
