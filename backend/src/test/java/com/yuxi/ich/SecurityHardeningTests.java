package com.yuxi.ich;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.activity.entity.IchActivity;
import com.yuxi.ich.activity.mapper.IchActivityMapper;
import com.yuxi.ich.ai.entity.AiChat;
import com.yuxi.ich.ai.mapper.AiChatMapper;
import com.yuxi.ich.article.entity.CmsArticle;
import com.yuxi.ich.article.mapper.CmsArticleMapper;
import com.yuxi.ich.common.util.ClientIpUtils;
import com.yuxi.ich.project.entity.IchProject;
import com.yuxi.ich.project.mapper.IchProjectMapper;
import com.yuxi.ich.security.TokenBlacklist;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全加固专项测试（2026-12 答辩前）。
 *
 * <p>覆盖三个问题：
 * <ol>
 *   <li>公开评论接口只允许读取公开可见目标的评论；</li>
 *   <li>AI refs / feedback 必须校验会话归属，游客凭 sessionId 读取自己的会话；</li>
 *   <li>X-Forwarded-For 仅在可信代理场景下解析，默认只用 remoteAddr。</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("安全加固专项测试")
class SecurityHardeningTests {

    private static final int T_PROJECT = 1;
    private static final int T_ARTICLE = 2;
    private static final int T_ACTIVITY = 3;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    @Autowired
    private IchProjectMapper projectMapper;

    @Autowired
    private CmsArticleMapper articleMapper;

    @Autowired
    private IchActivityMapper activityMapper;

    @Autowired
    private AiChatMapper chatMapper;

    private final ObjectMapper om = new ObjectMapper();

    @BeforeEach
    void reset() {
        tokenBlacklist.clear();
    }

    // ==================== 问题一：评论可见性 ====================

    @Test
    @DisplayName("S1. 评论只对公开目标开放：已发布可读，未发布/已删除/不存在返回 404")
    void commentsOnlyForPublicTargets() throws Exception {
        Long pubProject = insertProject(1);
        Long pendingProject = insertProject(0);
        Long pubArticle = insertArticle(1);
        Long deletedArticle = insertArticle(1);
        articleMapper.deleteById(deletedArticle);
        Long openActivity = insertActivity(1);
        Long pendingActivity = insertActivity(0);
        Long cancelledActivity = insertActivity(5);
        Long endedActivity = insertActivity(4);
        try {
            assertThat(commentsCode(T_PROJECT, pubProject)).isEqualTo(200);
            assertThat(commentsCode(T_PROJECT, pendingProject)).isEqualTo(404);
            assertThat(commentsCode(T_ARTICLE, pubArticle)).isEqualTo(200);
            assertThat(commentsCode(T_ARTICLE, deletedArticle)).isEqualTo(404);
            // 公开活动（状态1）可读；待审核0、已取消5、已结束4 不属公开集合
            assertThat(commentsCode(T_ACTIVITY, openActivity)).isEqualTo(200);
            assertThat(commentsCode(T_ACTIVITY, pendingActivity)).isEqualTo(404);
            assertThat(commentsCode(T_ACTIVITY, cancelledActivity)).isEqualTo(404);
            assertThat(commentsCode(T_ACTIVITY, endedActivity)).isEqualTo(404);
            // 不存在的 targetId 不得回退为其他记录
            assertThat(commentsCode(T_PROJECT, 999999L)).isEqualTo(404);
            assertThat(commentsCode(T_ARTICLE, 999999L)).isEqualTo(404);
            assertThat(commentsCode(T_ACTIVITY, 999999L)).isEqualTo(404);
        } finally {
            projectMapper.deleteById(pubProject);
            projectMapper.deleteById(pendingProject);
            articleMapper.deleteById(pubArticle);
            articleMapper.deleteById(deletedArticle);
            activityMapper.deleteById(openActivity);
            activityMapper.deleteById(pendingActivity);
            activityMapper.deleteById(cancelledActivity);
            activityMapper.deleteById(endedActivity);
        }
    }

    @Test
    @DisplayName("S1b. 评论接口非法 targetType 仍按参数错误 400 返回")
    void commentsRejectInvalidTargetType() throws Exception {
        assertThat(call("GET", "/api/interaction/comments?targetType=99&targetId=1", null, null)
                .get("code").asInt()).isEqualTo(400);
        assertThat(call("GET", "/api/interaction/comments?targetId=1", null, null)
                .get("code").asInt()).isEqualTo(400);
    }

    // ==================== 问题二：AI refs 会话归属 ====================

    @Test
    @DisplayName("S2. 登录用户只能读取自己的会话引用；管理员不设前台例外")
    void loggedInUserCanReadOwnRefsOnly() throws Exception {
        JsonNode user = login("user");
        JsonNode other = login("inheritor");
        JsonNode admin = login("admin");
        Long userChat = insertChat(user.get("userId").asLong(), "user-session-1", "[]");
        Long otherChat = insertChat(other.get("userId").asLong(), "other-session-1", "[]");
        Long guestChat = insertChat(null, "guest-session-x", "[]");
        try {
            assertThat(refsCode(userChat, user.get("accessToken").asText(), null)).isEqualTo(200);
            assertThat(refsCode(otherChat, user.get("accessToken").asText(), null)).isEqualTo(403);
            // 登录用户即使知道 sessionId，也不能读取游客会话
            assertThat(refsCode(guestChat, user.get("accessToken").asText(), "guest-session-x"))
                    .isEqualTo(403);
            // 管理员前台 refs 同样不放行他人会话（管理端走 chatLogs 审计接口）
            assertThat(refsCode(otherChat, admin.get("accessToken").asText(), null)).isEqualTo(403);
        } finally {
            chatMapper.deleteById(userChat);
            chatMapper.deleteById(otherChat);
            chatMapper.deleteById(guestChat);
        }
    }

    @Test
    @DisplayName("S3. 游客只能凭 sessionId 读取自己的会话引用")
    void guestCanReadOwnSessionRefsOnly() throws Exception {
        Long guestChat = insertChat(null, "guest-session-1", "[]");
        Long guestChat2 = insertChat(null, "guest-session-2", "[]");
        JsonNode user = login("user");
        Long userChat = insertChat(user.get("userId").asLong(), "user-session-2", "[]");
        try {
            assertThat(refsCode(guestChat, null, "guest-session-1")).isEqualTo(200);
            assertThat(refsCode(guestChat, null, "guest-session-2")).isEqualTo(403);
            assertThat(refsCode(guestChat, null, null)).isEqualTo(403);
            // 游客不能读取其他游客的会话
            assertThat(refsCode(guestChat2, null, "guest-session-1")).isEqualTo(403);
            // 游客不能读取登录用户的会话
            assertThat(refsCode(userChat, null, "user-session-2")).isEqualTo(403);
            // 不存在的 chatId 统一 404
            assertThat(refsCode(999999L, null, "whatever")).isEqualTo(404);
        } finally {
            chatMapper.deleteById(guestChat);
            chatMapper.deleteById(guestChat2);
            chatMapper.deleteById(userChat);
        }
    }

    @Test
    @DisplayName("S4. feedback 与 refs 使用同一归属判断")
    void feedbackUsesSameOwnershipRule() throws Exception {
        JsonNode user = login("user");
        JsonNode other = login("inheritor");
        Long userChat = insertChat(user.get("userId").asLong(), "fb-user", "[]");
        Long otherChat = insertChat(other.get("userId").asLong(), "fb-other", "[]");
        try {
            assertThat(feedbackCode(otherChat, user.get("accessToken").asText())).isEqualTo(403);
            assertThat(feedbackCode(userChat, user.get("accessToken").asText())).isEqualTo(200);
        } finally {
            chatMapper.deleteById(userChat);
            chatMapper.deleteById(otherChat);
        }
    }

    // ==================== 问题三：客户端 IP 解析 ====================

    @Test
    @DisplayName("S5. 默认不信任代理：伪造 X-Forwarded-For 不改变 remoteAddr")
    void clientIpIgnoresForwardedByDefault() {
        ClientIpUtils util = new ClientIpUtils(false, "");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("192.0.2.10");
        req.addHeader("X-Forwarded-For", "6.6.6.6");
        assertThat(util.resolve(req)).isEqualTo("192.0.2.10");

        // 同一真实来源、不同伪造头 → 同一个限流键，无法靠伪造头切换配额桶
        MockHttpServletRequest spoofed = new MockHttpServletRequest();
        spoofed.setRemoteAddr("192.0.2.10");
        spoofed.addHeader("X-Forwarded-For", "7.7.7.7");
        assertThat(util.resolve(spoofed)).isEqualTo(util.resolve(req));
    }

    @Test
    @DisplayName("S6. 可信代理开启：来源不可信仍用 remoteAddr，来源可信才解析 XFF")
    void clientIpTrustedProxyRules() {
        ClientIpUtils util = new ClientIpUtils(true, "10.0.0.1");

        MockHttpServletRequest untrusted = new MockHttpServletRequest();
        untrusted.setRemoteAddr("192.0.2.10");
        untrusted.addHeader("X-Forwarded-For", "6.6.6.6");
        assertThat(util.resolve(untrusted)).isEqualTo("192.0.2.10");

        MockHttpServletRequest trusted = new MockHttpServletRequest();
        trusted.setRemoteAddr("10.0.0.1");
        trusted.addHeader("X-Forwarded-For", "6.6.6.6, 203.0.113.7");
        // 最右侧 203.0.113.7 是可信代理追加的真实来源；左侧 6.6.6.6 为伪造，被忽略
        assertThat(util.resolve(trusted)).isEqualTo("203.0.113.7");

        MockHttpServletRequest trustedChain = new MockHttpServletRequest();
        trustedChain.setRemoteAddr("10.0.0.1");
        trustedChain.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");
        assertThat(util.resolve(trustedChain)).isEqualTo("203.0.113.7");
    }

    @Test
    @DisplayName("S7. 空值/非法 XFF 安全回退，remoteAddr 缺失时兜底 unknown")
    void clientIpMalformedHeaderFallsBack() {
        ClientIpUtils util = new ClientIpUtils(true, "10.0.0.1");

        MockHttpServletRequest invalid = new MockHttpServletRequest();
        invalid.setRemoteAddr("10.0.0.1");
        invalid.addHeader("X-Forwarded-For", "not-an-ip, 999.1.1.1");
        assertThat(util.resolve(invalid)).isEqualTo("10.0.0.1");

        MockHttpServletRequest blank = new MockHttpServletRequest();
        blank.setRemoteAddr("10.0.0.1");
        blank.addHeader("X-Forwarded-For", "   ");
        assertThat(util.resolve(blank)).isEqualTo("10.0.0.1");

        MockHttpServletRequest noRemote = new MockHttpServletRequest();
        noRemote.setRemoteAddr(null);
        assertThat(util.resolve(noRemote)).isEqualTo("unknown");

        // trust=true 但未配置可信代理 → 一律回退 remoteAddr
        ClientIpUtils noProxy = new ClientIpUtils(true, "");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("192.0.2.20");
        req.addHeader("X-Forwarded-For", "6.6.6.6");
        assertThat(noProxy.resolve(req)).isEqualTo("192.0.2.20");
    }

    // ==================== 工具方法 ====================

    private JsonNode call(String method, String url, String token, String body) throws Exception {
        var req = "POST".equals(method) ? post(url) : get(url);
        if (token != null) {
            req = req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req = req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        MvcResult r = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode login(String username) throws Exception {
        JsonNode b = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + username + "\",\"password\":\"123456\"}");
        assertThat(b.get("code").asInt()).isEqualTo(200);
        return b.get("data");
    }

    private int commentsCode(int targetType, long targetId) throws Exception {
        return call("GET", "/api/interaction/comments?targetType=" + targetType
                + "&targetId=" + targetId + "&pageSize=10", null, null).get("code").asInt();
    }

    private int refsCode(Long chatId, String token, String sessionId) throws Exception {
        String url = "/api/ai/chat/" + chatId + "/refs";
        if (sessionId != null) {
            url += "?sessionId=" + URLEncoder.encode(sessionId, StandardCharsets.UTF_8);
        }
        return call("GET", url, token, null).get("code").asInt();
    }

    private int feedbackCode(Long chatId, String token) throws Exception {
        return call("POST", "/api/ai/chat/" + chatId + "/feedback", token,
                "{\"useful\":true}").get("code").asInt();
    }

    private Long insertProject(int auditStatus) {
        IchProject p = new IchProject();
        p.setProjectName("安全测试项目-" + System.nanoTime());
        p.setLevel(4);
        p.setRegion("测试地区");
        p.setSummary("评论可见性测试");
        p.setAuditStatus(auditStatus);
        projectMapper.insert(p);
        return p.getId();
    }

    private Long insertArticle(int auditStatus) {
        CmsArticle a = new CmsArticle();
        a.setTitle("安全测试资讯-" + System.nanoTime());
        a.setAuditStatus(auditStatus);
        articleMapper.insert(a);
        return a.getId();
    }

    private Long insertActivity(int status) {
        IchActivity a = new IchActivity();
        a.setTitle("安全测试活动-" + System.nanoTime());
        a.setStartTime(LocalDateTime.now().plusDays(10));
        a.setEndTime(LocalDateTime.now().plusDays(10).plusHours(2));
        a.setQuota(10);
        a.setSigned(0);
        a.setVersion(0);
        a.setStatus(status);
        activityMapper.insert(a);
        return a.getId();
    }

    private Long insertChat(Long userId, String sessionId, String refsJson) {
        AiChat c = new AiChat();
        c.setUserId(userId);
        c.setSessionId(sessionId);
        c.setQuestion("安全测试问题-" + System.nanoTime());
        c.setAnswer("测试回答");
        c.setRefs(refsJson);
        chatMapper.insert(c);
        return c.getId();
    }
}