package com.yuxi.ich;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.project.entity.IchProject;
import com.yuxi.ich.project.mapper.IchProjectMapper;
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
 * 可见性边界补充测试：下架 / 软删项目的前台详情与互动拦截。
 *
 * <p>既有覆盖：待审核项目（InteractionModuleTests N6）、传承人未认证/已删（N17）、
 * 活动待审核/取消（N19/N20）、资讯待审核/驳回（ArticleModuleTests A7 等）。
 * 本类只补齐项目侧缺口：下架(audit=2)与软删(deleted=1)。
 *
 * <p>仅验证当前实现，不改变业务权限规则；临时对象留在 H2 内存库，重启即清。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("可见性边界补充测试：下架/软删项目拦截")
class VisibilityBoundaryTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private com.yuxi.ich.security.TokenBlacklist tokenBlacklist;

    @Autowired
    private IchProjectMapper projectMapper;

    private final ObjectMapper om = new ObjectMapper();

    /** 目标类型：1 项目 */
    private static final int T_PROJECT = 1;

    @BeforeEach
    void reset() {
        tokenBlacklist.clear();
    }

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

    private String login(String username) throws Exception {
        JsonNode b = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + username + "\",\"password\":\"123456\"}");
        assertThat(b.get("code").asInt()).isEqualTo(200);
        return b.get("data").get("accessToken").asText();
    }

    private IchProject newTempPublishedProject() {
        IchProject p = new IchProject();
        p.setProjectName("边界测试临时项目-" + System.nanoTime());
        p.setLevel(4);
        p.setRegion("测试地区");
        p.setSummary("可见性边界临时对象");
        p.setAuditStatus(1);
        projectMapper.insert(p);
        return p;
    }

    @Test
    @DisplayName("B1. 下架(audit=2)项目：前台详情、收藏、点赞、评论均被 404 拦截")
    void offlineProjectIsHidden() throws Exception {
        IchProject pub = newTempPublishedProject();
        Long id = pub.getId();
        try {
            projectMapper.update(null, Wrappers.<IchProject>lambdaUpdate()
                    .set(IchProject::getAuditStatus, 2).eq(IchProject::getId, id));

            // 游客详情
            assertThat(call("GET", "/api/project/" + id, null, null).get("code").asInt())
                    .isEqualTo(404);

            String user = login("user");
            // 收藏
            assertThat(call("POST", "/api/interaction/favorite?targetType=" + T_PROJECT
                    + "&targetId=" + id, user, null).get("code").asInt()).isEqualTo(404);
            // 点赞
            assertThat(call("POST", "/api/interaction/like?targetType=" + T_PROJECT
                    + "&targetId=" + id, user, null).get("code").asInt()).isEqualTo(404);
            // 评论
            assertThat(call("POST", "/api/interaction/comment", user,
                    "{\"targetType\":" + T_PROJECT + ",\"targetId\":" + id
                            + ",\"content\":\"下架项目评论拦截\"}").get("code").asInt())
                    .isEqualTo(404);
        } finally {
            // 还原为已发布，避免影响同库其他用例
            projectMapper.update(null, Wrappers.<IchProject>lambdaUpdate()
                    .set(IchProject::getAuditStatus, 1).eq(IchProject::getId, id));
        }
    }

    @Test
    @DisplayName("B2. 软删(deleted=1)项目：详情、点赞、评论单独调用均被 404 拦截")
    void softDeletedProjectLikeCommentBlocked() throws Exception {
        IchProject pub = newTempPublishedProject();
        Long id = pub.getId();
        projectMapper.deleteById(id);

        // 游客详情
        assertThat(call("GET", "/api/project/" + id, null, null).get("code").asInt())
                .isEqualTo(404);

        String user = login("user");
        // 点赞单独调用
        assertThat(call("POST", "/api/interaction/like?targetType=" + T_PROJECT
                + "&targetId=" + id, user, null).get("code").asInt()).isEqualTo(404);
        // 评论单独调用
        assertThat(call("POST", "/api/interaction/comment", user,
                "{\"targetType\":" + T_PROJECT + ",\"targetId\":" + id
                        + ",\"content\":\"软删项目评论拦截\"}").get("code").asInt())
                .isEqualTo(404);
    }
}
