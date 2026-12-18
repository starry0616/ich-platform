package com.yuxi.ich;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.activity.entity.IchActivity;
import com.yuxi.ich.activity.mapper.IchActivityMapper;
import com.yuxi.ich.inheritor.entity.IchInheritor;
import com.yuxi.ich.inheritor.mapper.IchInheritorMapper;
import com.yuxi.ich.project.entity.IchProject;
import com.yuxi.ich.project.mapper.IchProjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用户互动模块集成测试。
 *
 * <p>业务重点：收藏与点赞的<b>幂等性</b>。
 * 同一用户重复点击不应产生多条记录、也不应重复计数；
 * 取消后重新收藏要能成功（这一点如果不清理历史逻辑删除行会撞唯一约束）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("用户互动模块集成测试")
class InteractionModuleTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private com.yuxi.ich.security.TokenBlacklist tokenBlacklist;

    @Autowired
    private IchInheritorMapper inheritorMapper;

    @Autowired
    private IchActivityMapper activityMapper;

    @Autowired
    private IchProjectMapper projectMapper;

    private final ObjectMapper om = new ObjectMapper();

    /** 目标类型：1 项目，2 资讯，3 活动，4 传承人 */
    private static final int T_PROJECT = 1;
    private static final int T_ARTICLE = 2;
    private static final int T_ACTIVITY = 3;
    private static final int T_INHERITOR = 4;

    @BeforeEach
    void reset() {
        tokenBlacklist.clear();
    }

    private JsonNode call(String method, String url, String token, String body) throws Exception {
        var req = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url);
            case "DELETE" -> delete(url);
            default -> get(url);
        };
        if (token != null) {
            req = req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req = req.contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body);
        }
        MvcResult r = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String token(String username) throws Exception {
        JsonNode b = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + username + "\",\"password\":\"123456\"}");
        assertThat(b.get("code").asInt()).isEqualTo(200);
        return b.get("data").get("accessToken").asText();
    }

    // ==================== 收藏幂等 ====================

    @Test
    @DisplayName("N1. 收藏 → 取消 → 再收藏，状态正确切换且不报唯一键冲突")
    void favoriteToggleIdempotent() throws Exception {
        // 全新账号隔离种子预置收藏，确保首次点击必为收藏分支
        String uname = "tog" + System.currentTimeMillis() % 1000000;
        assertThat(call("POST", "/api/auth/register", null,
                "{\"username\":\"" + uname + "\",\"password\":\"abc12345\"}")
                .get("code").asInt()).isEqualTo(200);
        String t = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + uname + "\",\"password\":\"abc12345\"}")
                .get("data").get("accessToken").asText();
        String url = "/api/interaction/favorite?targetType=" + T_PROJECT + "&targetId=2";

        // 第一次：收藏
        JsonNode r1 = call("POST", url, t, null);
        assertThat(r1.get("code").asInt()).isEqualTo(200);
        assertThat(r1.get("data").get("active").asBoolean()).isTrue();

        // 再点一次：取消
        JsonNode r2 = call("POST", url, t, null);
        assertThat(r2.get("data").get("active").asBoolean()).isFalse();

        // 第三次：重新收藏 —— 这一步若不清理历史逻辑删除行会撞唯一约束
        JsonNode r3 = call("POST", url, t, null);
        assertThat(r3.get("code").asInt()).isEqualTo(200);
        assertThat(r3.get("data").get("active").asBoolean()).isTrue();

        // 状态查询应与最后一次操作一致
        JsonNode st = call("GET", "/api/interaction/state?targetType=" + T_PROJECT
                + "&targetId=2", t, null);
        assertThat(st.get("data").get("favorited").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("N2. 点赞开关独立于收藏，两者互不影响")
    void likeIndependentFromFavorite() throws Exception {
        String t = token("user");
        long targetId = 3L;

        // 点赞
        JsonNode like = call("POST", "/api/interaction/like?targetType=" + T_PROJECT
                + "&targetId=" + targetId, t, null);
        assertThat(like.get("code").asInt()).isEqualTo(200);
        assertThat(like.get("data").get("active").asBoolean()).isTrue();

        // 收藏同一目标
        JsonNode fav = call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=" + targetId, t, null);
        assertThat(fav.get("data").get("active").asBoolean()).isTrue();

        JsonNode st = call("GET", "/api/interaction/state?targetType=" + T_PROJECT
                + "&targetId=" + targetId, t, null);
        assertThat(st.get("data").get("liked").asBoolean()).isTrue();
        assertThat(st.get("data").get("favorited").asBoolean()).isTrue();

        // 取消点赞，收藏应保持
        call("POST", "/api/interaction/like?targetType=" + T_PROJECT + "&targetId=" + targetId,
                t, null);
        JsonNode st2 = call("GET", "/api/interaction/state?targetType=" + T_PROJECT
                + "&targetId=" + targetId, t, null);
        assertThat(st2.get("data").get("liked").asBoolean()).isFalse();
        assertThat(st2.get("data").get("favorited").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("N3. 收藏维护目标对象的 favorite_count 计数")
    void favoriteMaintainsCounter() throws Exception {
        String t = token("user");
        long targetId = 6L;

        int before = call("GET", "/api/project/" + targetId, t, null)
                .get("data").get("favoriteCount").asInt();

        call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=" + targetId, t, null);
        int afterAdd = call("GET", "/api/project/" + targetId, null, null)
                .get("data").get("favoriteCount").asInt();
        assertThat(afterAdd).isEqualTo(before + 1);

        call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=" + targetId, t, null);
        int afterCancel = call("GET", "/api/project/" + targetId, null, null)
                .get("data").get("favoriteCount").asInt();
        assertThat(afterCancel).isEqualTo(before);
    }

    @Test
    @DisplayName("N4. 未登录不能收藏/点赞（401）")
    void interactionRequiresLogin() throws Exception {
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=1", null, null).get("code").asInt()).isEqualTo(401);
        assertThat(call("POST", "/api/interaction/like?targetType=" + T_PROJECT
                + "&targetId=1", null, null).get("code").asInt()).isEqualTo(401);
    }

    @Test
    @DisplayName("N5. 目标类型非法或目标不存在时被拦截")
    void invalidTarget() throws Exception {
        String t = token("user");
        assertThat(call("POST", "/api/interaction/favorite?targetType=9&targetId=1", t, null)
                .get("code").asInt()).isEqualTo(400);
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=999999", t, null).get("code").asInt()).isEqualTo(404);
    }

    @Test
    @DisplayName("N6. 不能对未发布内容互动（待审核项目返回 404）")
    void cannotInteractWithPending() throws Exception {
        String t = token("user");
        // 运行时查询待审核项目，不硬编码自增主键
        IchProject pending = projectMapper.selectOne(
                Wrappers.<IchProject>lambdaQuery().eq(IchProject::getAuditStatus, 0).last("LIMIT 1"));
        assertThat(pending).isNotNull();
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=" + pending.getId(), t, null).get("code").asInt()).isEqualTo(404);
    }

    @Test
    @DisplayName("N7. 可以对资讯与活动互动（多态关联覆盖三类目标）")
    void interactWithAllTargetTypes() throws Exception {
        String t = token("user");
        assertThat(call("POST", "/api/interaction/like?targetType=" + T_ARTICLE
                + "&targetId=1", t, null).get("code").asInt()).isEqualTo(200);
        assertThat(call("POST", "/api/interaction/like?targetType=" + T_ACTIVITY
                + "&targetId=1", t, null).get("code").asInt()).isEqualTo(200);
    }

    // ==================== 评论 ====================

    @Test
    @DisplayName("N8. 发表评论并出现在评论列表（公开可读，带昵称）")
    void commentAndList() throws Exception {
        String t = token("user");
        String content = "集成测试评论-" + System.currentTimeMillis() % 1000000;

        JsonNode c = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":7,\"content\":\"" + content + "\"}");
        assertThat(c.get("code").asInt()).isEqualTo(200);
        long commentId = c.get("data").asLong();
        assertThat(commentId).isGreaterThan(0);

        // 评论列表是公开接口，不带令牌也能读
        JsonNode list = call("GET", "/api/interaction/comments?targetType=" + T_PROJECT
                + "&targetId=7&pageSize=50", null, null);
        assertThat(list.get("code").asInt()).isEqualTo(200);
        boolean found = false;
        for (JsonNode n : list.get("data").get("records")) {
            if (n.get("id").asLong() == commentId) {
                assertThat(n.get("content").asText()).isEqualTo(content);
                found = true;
            }
        }
        assertThat(found).isTrue();
    }

    @Test
    @DisplayName("N9. 评论内容为空或超长被拦截（400）")
    void commentValidation() throws Exception {
        String t = token("user");
        assertThat(call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":8,\"content\":\"   \"}")
                .get("code").asInt()).isEqualTo(400);

        String tooLong = "字".repeat(501);
        assertThat(call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":8,\"content\":\"" + tooLong + "\"}")
                .get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("N10. 回复评论成功；回复不属于当前内容的评论被拒")
    void replyComment() throws Exception {
        String t = token("user");
        JsonNode parent = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":9,\"content\":\"父评论\"}");
        long parentId = parent.get("data").asLong();

        // 合法的回复
        JsonNode reply = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":9,\"content\":\"回复内容\","
                        + "\"parentId\":" + parentId + "}");
        assertThat(reply.get("code").asInt()).isEqualTo(200);

        // 把该评论挂到另一个目标对象下，应被拒绝
        JsonNode bad = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":10,\"content\":\"跨对象回复\","
                        + "\"parentId\":" + parentId + "}");
        assertThat(bad.get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("N11. 未登录不能发表评论（401）")
    void commentRequiresLogin() throws Exception {
        assertThat(call("POST", "/api/interaction/comment", null,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":1,\"content\":\"匿名评论\"}")
                .get("code").asInt()).isEqualTo(401);
    }

    // ==================== 我的收藏与删除 ====================

    @Test
    @DisplayName("N12. 我的收藏列表带出目标标题，跨项目与资讯")
    void myFavorites() throws Exception {
        // 用一个新账号，避免受其他用例的收藏影响
        String uname = "fav" + System.currentTimeMillis() % 1000000;
        assertThat(call("POST", "/api/auth/register", null,
                "{\"username\":\"" + uname + "\",\"password\":\"abc12345\"}")
                .get("code").asInt()).isEqualTo(200);
        JsonNode lb = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + uname + "\",\"password\":\"abc12345\"}");
        String t = lb.get("data").get("accessToken").asText();

        // 收藏一个项目 + 一篇资讯
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                + "&targetId=1", t, null).get("code").asInt()).isEqualTo(200);
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_ARTICLE
                + "&targetId=1", t, null).get("code").asInt()).isEqualTo(200);

        JsonNode mine = call("GET", "/api/interaction/my/favorites?pageSize=50", t, null);
        assertThat(mine.get("code").asInt()).isEqualTo(200);
        assertThat(mine.get("data").get("total").asLong()).isEqualTo(2L);

        boolean hasTitle = false;
        for (JsonNode n : mine.get("data").get("records")) {
            if (n.hasNonNull("targetTitle") && !n.get("targetTitle").asText().isBlank()) {
                hasTitle = true;
            }
        }
        assertThat(hasTitle).isTrue();
    }

    @Test
    @DisplayName("N13. 删除自己的评论成功；删除他人评论返回 403")
    void removeOwnership() throws Exception {
        String t = token("user");
        JsonNode c = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":11,\"content\":\"待删除评论\"}");
        long id = c.get("data").asLong();
        assertThat(call("DELETE", "/api/interaction/" + id, t, null).get("code").asInt())
                .isEqualTo(200);

        // 用另一个账号删同一条（已被删，返回 404）以及删他人评论（403）
        String other = token("inheritor");
        JsonNode c2 = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":12,\"content\":\"他人评论\"}");
        long id2 = c2.get("data").asLong();
        JsonNode forbidden = call("DELETE", "/api/interaction/" + id2, other, null);
        assertThat(forbidden.get("code").asInt()).isEqualTo(403);
    }

    @Test
    @DisplayName("N14. 管理员可屏蔽评论；屏蔽后不出现在评论列表")
    void adminBlockComment() throws Exception {
        String admin = token("admin");
        String user = token("user");
        String content = "待屏蔽评论-" + System.currentTimeMillis() % 1000000;

        JsonNode c = call("POST", "/api/interaction/comment", user,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":13,\"content\":\"" + content + "\"}");
        long id = c.get("data").asLong();

        // 屏蔽
        assertThat(call("PUT", "/api/interaction/" + id + "/status?status=0", admin, null)
                .get("code").asInt()).isEqualTo(200);

        // 列表中不应再出现
        JsonNode list = call("GET", "/api/interaction/comments?targetType=" + T_PROJECT
                + "&targetId=13&pageSize=50", null, null);
        for (JsonNode n : list.get("data").get("records")) {
            assertThat(n.get("id").asLong()).isNotEqualTo(id);
        }
    }

    @Test
    @DisplayName("N15. 普通用户不能屏蔽评论（403），状态取值非法返回 400")
    void blockCommentGuards() throws Exception {
        String user = token("user");
        String admin = token("admin");
        // 用存在的已发布项目 id=2；换成不存在的 id 会拿到 404，data 为 null 导致后续断言 NPE
        JsonNode c = call("POST", "/api/interaction/comment", user,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":2,\"content\":\"权限测试评论\"}");
        assertThat(c.get("code").asInt()).isEqualTo(200);
        long id = c.get("data").asLong();

        assertThat(call("PUT", "/api/interaction/" + id + "/status?status=0", user, null)
                .get("code").asInt()).isEqualTo(403);
        assertThat(call("PUT", "/api/interaction/" + id + "/status?status=9", admin, null)
                .get("code").asInt()).isEqualTo(400);
    }

    // ==================== 传承人（目标类型 4） ====================

    @Test
    @DisplayName("N16. 已认证传承人可收藏/取消、点赞/取消、评论，且出现在我的收藏")
    void interactWithCertifiedInheritor() throws Exception {
        // 新账号隔离，避免其他用例的收藏影响 total 断言
        String uname = "inh" + System.currentTimeMillis() % 1000000;
        assertThat(call("POST", "/api/auth/register", null,
                "{\"username\":\"" + uname + "\",\"password\":\"abc12345\"}")
                .get("code").asInt()).isEqualTo(200);
        String t = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + uname + "\",\"password\":\"abc12345\"}")
                .get("data").get("accessToken").asText();

        // 种子传承人 id=1（李文，cert_status=1 已认证）
        final long inhId = 1L;

        // 收藏 → 取消 → 再收藏，状态切换正确
        JsonNode fav1 = call("POST", "/api/interaction/favorite?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);
        assertThat(fav1.get("code").asInt()).isEqualTo(200);
        assertThat(fav1.get("data").get("active").asBoolean()).isTrue();
        call("POST", "/api/interaction/favorite?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);
        JsonNode stOff = call("GET", "/api/interaction/state?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);
        assertThat(stOff.get("data").get("favorited").asBoolean()).isFalse();
        call("POST", "/api/interaction/favorite?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);

        // 点赞 → 取消，独立于收藏
        JsonNode like = call("POST", "/api/interaction/like?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);
        assertThat(like.get("data").get("active").asBoolean()).isTrue();
        call("POST", "/api/interaction/like?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);
        JsonNode st = call("GET", "/api/interaction/state?targetType=" + T_INHERITOR
                + "&targetId=" + inhId, t, null);
        assertThat(st.get("data").get("liked").asBoolean()).isFalse();
        assertThat(st.get("data").get("favorited").asBoolean()).isTrue();

        // 评论提交并出现在公开评论列表
        String content = "传承人评论-" + System.currentTimeMillis() % 1000000;
        JsonNode c = call("POST", "/api/interaction/comment", t,
                "{\"targetType\":" + T_INHERITOR + ",\"targetId\":" + inhId
                        + ",\"content\":\"" + content + "\"}");
        assertThat(c.get("code").asInt()).isEqualTo(200);
        JsonNode list = call("GET", "/api/interaction/comments?targetType=" + T_INHERITOR
                + "&targetId=" + inhId + "&pageSize=50", null, null);
        boolean found = false;
        for (JsonNode n : list.get("data").get("records")) {
            if (content.equals(n.get("content").asText())) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        // 我的收藏：仅收藏了该传承人，total=1，类型 4 且带传承人名称
        JsonNode mine = call("GET", "/api/interaction/my/favorites?pageSize=50", t, null);
        assertThat(mine.get("data").get("total").asLong()).isEqualTo(1L);
        JsonNode row = mine.get("data").get("records").get(0);
        assertThat(row.get("targetType").asInt()).isEqualTo(T_INHERITOR);
        assertThat(row.get("targetId").asLong()).isEqualTo(inhId);
        assertThat(row.get("targetTitle").asText()).isNotBlank();
    }

    @Test
    @DisplayName("N17. 不存在/未认证/已删除传承人不能成为有效互动目标（404）")
    void cannotInteractWithInvalidInheritor() throws Exception {
        String t = token("user");

        // 不存在的传承人
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_INHERITOR
                + "&targetId=999999", t, null).get("code").asInt()).isEqualTo(404);

        // 临时构造待审核（cert_status=0）传承人，不可互动
        IchInheritor pending = new IchInheritor();
        pending.setName("待审临时传承人");
        pending.setCertStatus(0);
        inheritorMapper.insert(pending);
        Long pendingId = pending.getId();
        try {
            assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_INHERITOR
                    + "&targetId=" + pendingId, t, null).get("code").asInt()).isEqualTo(404);
            assertThat(call("POST", "/api/interaction/like?targetType=" + T_INHERITOR
                    + "&targetId=" + pendingId, t, null).get("code").asInt()).isEqualTo(404);
        } finally {
            inheritorMapper.deleteById(pendingId);
        }

        // 临时构造传承人后逻辑删除，不可互动
        IchInheritor removed = new IchInheritor();
        removed.setName("已删临时传承人");
        removed.setCertStatus(1);
        inheritorMapper.insert(removed);
        Long removedId = removed.getId();
        inheritorMapper.deleteById(removedId);
        assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_INHERITOR
                + "&targetId=" + removedId, t, null).get("code").asInt()).isEqualTo(404);
    }

    // ==================== 第19批：非公开活动禁止新增互动 ====================

    private Long insertActivity(int status) {
        IchActivity a = new IchActivity();
        a.setTitle("互动校验活动" + System.nanoTime());
        a.setStartTime(LocalDateTime.now().plusDays(10));
        a.setEndTime(LocalDateTime.now().plusDays(10).plusHours(2));
        a.setQuota(10);
        a.setSigned(0);
        a.setVersion(0);
        a.setStatus(status);
        activityMapper.insert(a);
        return a.getId();
    }

    @Test
    @DisplayName("N18. status=1 公开活动可收藏、点赞、评论成功")
    void interactWithOpenActivity() throws Exception {
        String t = token("user");
        Long id = insertActivity(1);
        try {
            assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null).get("data").get("active").asBoolean())
                    .isTrue();
            assertThat(call("POST", "/api/interaction/like?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null).get("data").get("active").asBoolean())
                    .isTrue();
            JsonNode c = call("POST", "/api/interaction/comment", t,
                    "{\"targetType\":" + T_ACTIVITY + ",\"targetId\":" + id
                            + ",\"content\":\"公开活动评论\"}");
            assertThat(c.get("code").asInt()).isEqualTo(200);
        } finally {
            activityMapper.deleteById(id);
        }
    }

    @Test
    @DisplayName("N19. status=0 待审核活动新增收藏/点赞/评论被拒(404)，且不产生记录")
    void cannotInteractWithPendingActivity() throws Exception {
        String t = token("user");
        Long id = insertActivity(0);
        try {
            assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null).get("code").asInt()).isEqualTo(404);
            assertThat(call("POST", "/api/interaction/like?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null).get("code").asInt()).isEqualTo(404);
            assertThat(call("POST", "/api/interaction/comment", t,
                    "{\"targetType\":" + T_ACTIVITY + ",\"targetId\":" + id
                            + ",\"content\":\"不该出现\"}").get("code").asInt())
                    .isEqualTo(404);

            // 拒绝后无收藏记录
            JsonNode st = call("GET", "/api/interaction/state?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null);
            assertThat(st.get("data").get("favorited").asBoolean()).isFalse();
            assertThat(st.get("data").get("liked").asBoolean()).isFalse();
            // 未发布活动的评论列表同样不可读（404，不泄露评论信息）
            assertThat(call("GET", "/api/interaction/comments?targetType="
                    + T_ACTIVITY + "&targetId=" + id + "&pageSize=50", null, null)
                    .get("code").asInt()).isEqualTo(404);
        } finally {
            activityMapper.deleteById(id);
        }
    }

    @Test
    @DisplayName("N20. status=5 已取消活动新增收藏/点赞/评论被拒(404)，且不产生记录")
    void cannotInteractWithCancelledActivity() throws Exception {
        String t = token("user");
        Long id = insertActivity(5);
        try {
            assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null).get("code").asInt()).isEqualTo(404);
            assertThat(call("POST", "/api/interaction/like?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null).get("code").asInt()).isEqualTo(404);
            assertThat(call("POST", "/api/interaction/comment", t,
                    "{\"targetType\":" + T_ACTIVITY + ",\"targetId\":" + id
                            + ",\"content\":\"不该出现\"}").get("code").asInt())
                    .isEqualTo(404);

            JsonNode st = call("GET", "/api/interaction/state?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null);
            assertThat(st.get("data").get("favorited").asBoolean()).isFalse();
            assertThat(st.get("data").get("liked").asBoolean()).isFalse();
        } finally {
            activityMapper.deleteById(id);
        }
    }

    @Test
    @DisplayName("N21. 活动被取消后，本人仍可取消此前已有的收藏（取消放行，不被404挡住）")
    void canCancelFavoriteAfterActivityCancelled() throws Exception {
        String t = token("user");
        Long id = insertActivity(1);
        try {
            // 公开状态下先收藏成功
            JsonNode fav = call("POST", "/api/interaction/favorite?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null);
            assertThat(fav.get("data").get("active").asBoolean()).isTrue();

            // 活动被审核取消(5)
            IchActivity act = activityMapper.selectById(id);
            act.setStatus(5);
            activityMapper.updateById(act);

            // 再次点击 → 走取消分支，应成功取消（active=false），而不是被404拒绝
            JsonNode off = call("POST", "/api/interaction/favorite?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null);
            assertThat(off.get("code").asInt()).isEqualTo(200);
            assertThat(off.get("data").get("active").asBoolean()).isFalse();

            JsonNode st = call("GET", "/api/interaction/state?targetType=" + T_ACTIVITY
                    + "&targetId=" + id, t, null);
            assertThat(st.get("data").get("favorited").asBoolean()).isFalse();
        } finally {
            activityMapper.deleteById(id);
        }
    }
}
