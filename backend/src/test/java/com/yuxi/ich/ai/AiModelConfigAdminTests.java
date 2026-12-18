package com.yuxi.ich.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.ai.config.AiProperties;
import com.yuxi.ich.ai.dto.ConnectionTestResult;
import com.yuxi.ich.ai.service.AiConnectionTester;
import com.yuxi.ich.ai.service.AiModelConfigService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * AI 模型管理后台集成测试：配置保存与快照刷新、脱敏不回显、权限边界、
 * 测试失败不覆盖原配置、默认离线降级。
 *
 * <p>外部模型调用与密钥加解密均以 MockBean 隔离，不发起真实外部请求。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("AI 模型管理：配置、权限、安全与降级")
class AiModelConfigAdminTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    @Autowired
    private AiModelConfigService configService;

    @Autowired
    private AiProperties properties;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private AiConnectionTester connectionTester;

    private final ObjectMapper om = new ObjectMapper();

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
        tokenBlacklist.clear();
        adminToken = login("admin", "123456");
        userToken = login("user", "123456");

        when(connectionTester.test(any(), any(), any()))
                .thenReturn(ConnectionTestResult.of(true, AiConnectionTester.SUCCESS, 200,
                        "连接成功，模型可正常响应", 88L, "glm-4-flash"));
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM ai_model_config");
        configService.refresh();
    }

    @Test
    @DisplayName("M1. 管理员保存配置后快照生效，回显脱敏且不泄露明文")
    void adminSavePersistsAndMasks() throws Exception {
        String secret = "sk-admin-secret-xyz";
        String body = "{\"provider\":\"glm\",\"modelName\":\"glm-4-flash\",\"apiKey\":\""
                + secret + "\",\"enabled\":true,\"temperature\":0.3,\"maxTokens\":800,\"maxHistory\":4}";
        MvcResult save = mockMvc.perform(put("/api/admin/ai/config")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
        JsonNode saveJson = om.readTree(save.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(saveJson.get("code").asInt()).isEqualTo(200);

        MvcResult get = mockMvc.perform(get("/api/admin/ai/config")
                        .header("Authorization", "Bearer " + adminToken)).andReturn();
        String content = get.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode json = om.readTree(content);
        assertThat(json.get("data").get("enabled").asBoolean()).isTrue();
        assertThat(json.get("data").get("hasKey").asBoolean()).isTrue();
        assertThat(json.get("data").get("keyMasked").asText()).isNotBlank();
        // 明文密钥不得出现在响应中
        assertThat(content).doesNotContain(secret);
        // 密钥不落库：密文列与脱敏列均为空
        assertThat(dbCiphertext()).isNull();
        assertThat(dbMasked()).isNull();
    }

    @Test
    @DisplayName("M2. 未登录访问配置接口被拒绝(401)")
    void anonymousRejected() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/ai/config")).andReturn();
        JsonNode json = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(json.get("code").asInt()).isEqualTo(401);
    }

    @Test
    @DisplayName("M3. 普通用户访问配置接口被拒绝(403)")
    void plainUserRejected() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/ai/config")
                .header("Authorization", "Bearer " + userToken)).andReturn();
        JsonNode json = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(json.get("code").asInt()).isEqualTo(403);
    }

    @Test
    @DisplayName("M4. 连接测试失败不覆盖原有可用配置")
    void failedTestDoesNotOverwriteConfig() throws Exception {
        // 先保存一个启用配置
        String saveBody = "{\"provider\":\"siliconflow\",\"modelName\":\"Qwen/Qwen2.5-7B-Instruct\","
                + "\"apiKey\":\"sk-first-key\",\"enabled\":true,\"temperature\":0.3,\"maxTokens\":800,\"maxHistory\":4}";
        mockMvc.perform(put("/api/admin/ai/config")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(saveBody)).andReturn();

        // 模拟测试返回限流失败
        when(connectionTester.test(any(), any(), any()))
                .thenReturn(ConnectionTestResult.of(false, AiConnectionTester.RATE_LIMITED, 429,
                        "触发频率限制或额度不足", 100L, "Qwen/Qwen2.5-7B-Instruct"));

        String testBody = "{\"provider\":\"siliconflow\",\"modelName\":\"Qwen/Qwen2.5-7B-Instruct\"}";
        mockMvc.perform(post("/api/admin/ai/config/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(testBody)).andReturn();

        // 原配置仍在：启用状态与脱敏串未被测试结果覆盖
        MvcResult get = mockMvc.perform(get("/api/admin/ai/config")
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        JsonNode json = om.readTree(get.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(json.get("data").get("enabled").asBoolean()).isTrue();
        assertThat(json.get("data").get("providerCode").asText()).isEqualTo("siliconflow");
        assertThat(json.get("data").get("hasKey").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("M5. 默认无 DB 配置时命中问题走离线模板，其他业务不受影响")
    void offlineFallbackByDefault() throws Exception {
        String body = "{\"question\":\"白族扎染技艺\",\"sessionId\":\"cfg-test-session\"}";
        MvcResult r = mockMvc.perform(post("/api/ai/chat")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        JsonNode json = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(json.get("code").asInt()).isEqualTo(200);
        assertThat(json.get("data").get("hit").asBoolean()).isTrue();
        assertThat(json.get("data").get("sourceMode").asText()).isEqualTo("TEMPLATE");
    }

    @Test
    @DisplayName("M6. 清除密钥后内存 Key 清空、DB 不留密钥，问答降级离线")
    void clearKeyRemovesMemoryKeyAndFallsBackOffline() throws Exception {
        String secret = "sk-clear-me-xyz";
        String saveBody = "{\"provider\":\"glm\",\"modelName\":\"glm-4-flash\",\"apiKey\":\""
                + secret + "\",\"enabled\":true,\"temperature\":0.3,\"maxTokens\":800,\"maxHistory\":4}";
        mockMvc.perform(put("/api/admin/ai/config")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(saveBody)).andReturn();
        assertThat(configService.getSnapshot().getApiKey()).isEqualTo(secret);

        MvcResult del = mockMvc.perform(delete("/api/admin/ai/config/key")
                .header("Authorization", "Bearer " + adminToken)).andReturn();
        JsonNode delJson = om.readTree(del.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(delJson.get("code").asInt()).isEqualTo(200);
        assertThat(delJson.get("data").get("hasKey").asBoolean()).isFalse();
        assertThat(configService.getSnapshot().getApiKey()).isNullOrEmpty();

        // DB 不留任何密钥内容
        assertThat(dbCiphertext()).isNull();
        assertThat(dbMasked()).isNull();

        // 无 Key 时问答降级离线模板，不发起在线模型调用
        String body = "{\"question\":\"白族扎染技艺\",\"sessionId\":\"clear-key-session\"}";
        MvcResult chat = mockMvc.perform(post("/api/ai/chat")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        JsonNode chatJson = om.readTree(chat.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(chatJson.get("code").asInt()).isEqualTo(200);
        assertThat(chatJson.get("data").get("sourceMode").asText()).isEqualTo("TEMPLATE");
    }

    @Test
    @DisplayName("M7. 重启/刷新不从数据库恢复密钥，默认快照不携带 Key")
    void restartDoesNotRestoreKeyFromDb() throws Exception {
        String secret = "sk-restart-xyz";
        String saveBody = "{\"provider\":\"glm\",\"modelName\":\"glm-4-flash\",\"apiKey\":\""
                + secret + "\",\"enabled\":true,\"temperature\":0.3,\"maxTokens\":800,\"maxHistory\":4}";
        mockMvc.perform(put("/api/admin/ai/config")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(saveBody)).andReturn();

        // 运行期 refresh 保留内存 Key，不丢已填密钥
        configService.refresh();
        assertThat(configService.getSnapshot().getApiKey()).isEqualTo(secret);

        // 清除后再 refresh：DB 无密钥列可恢复，内存 Key 仍为空（模拟重启后不还原）
        configService.clearKey();
        configService.refresh();
        assertThat(configService.getSnapshot().getApiKey()).isNullOrEmpty();

        // 全新默认快照也不从环境变量携带 Key
        assertThat(AiModelConfigService.Snapshot.defaults(properties).getApiKey()).isNullOrEmpty();
    }

    @Test
    @DisplayName("M8. 普通用户与未登录不能读取或清除密钥配置")
    void nonAdminCannotAccessKeyEndpoints() throws Exception {
        MvcResult anon = mockMvc.perform(delete("/api/admin/ai/config/key")).andReturn();
        assertThat(om.readTree(anon.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("code").asInt()).isEqualTo(401);

        MvcResult user = mockMvc.perform(delete("/api/admin/ai/config/key")
                .header("Authorization", "Bearer " + userToken)).andReturn();
        assertThat(om.readTree(user.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("code").asInt()).isEqualTo(403);

        MvcResult userGet = mockMvc.perform(get("/api/admin/ai/config")
                .header("Authorization", "Bearer " + userToken)).andReturn();
        assertThat(om.readTree(userGet.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("code").asInt()).isEqualTo(403);
    }

    private String dbCiphertext() {
        return jdbc.queryForObject(
                "SELECT api_key_ciphertext FROM ai_model_config WHERE deleted = 0 LIMIT 1", String.class);
    }

    private String dbMasked() {
        return jdbc.queryForObject(
                "SELECT api_key_masked FROM ai_model_config WHERE deleted = 0 LIMIT 1", String.class);
    }

    private String login(String username, String password) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andReturn();
        JsonNode json = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(json.get("code").asInt()).isEqualTo(200);
        return json.get("data").get("accessToken").asText();
    }
}
