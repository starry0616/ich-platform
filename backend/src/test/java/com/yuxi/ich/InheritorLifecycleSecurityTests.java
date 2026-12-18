package com.yuxi.ich;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.article.entity.CmsArticle;
import com.yuxi.ich.article.mapper.CmsArticleMapper;
import com.yuxi.ich.common.constant.RoleConstants;
import com.yuxi.ich.common.constant.StatusConstants;
import com.yuxi.ich.inheritor.entity.IchInheritor;
import com.yuxi.ich.inheritor.mapper.IchInheritorMapper;
import com.yuxi.ich.interaction.entity.Interaction;
import com.yuxi.ich.interaction.mapper.InteractionMapper;
import com.yuxi.ich.security.TokenBlacklist;
import com.yuxi.ich.user.entity.SysRole;
import com.yuxi.ich.user.entity.SysUser;
import com.yuxi.ich.user.mapper.SysRoleMapper;
import com.yuxi.ich.user.mapper.SysUserMapper;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 传承人认证降级、删除互动清理、资讯收藏计数及 RefreshToken Header 专项测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("传承人角色降级、删除清理、资讯收藏计数与认证头专项测试")
class InheritorLifecycleSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IchInheritorMapper inheritorMapper;

    @Autowired
    private InteractionMapper interactionMapper;

    @Autowired
    private CmsArticleMapper articleMapper;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    private final ObjectMapper om = new ObjectMapper();
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        tokenBlacklist.clear();
        adminToken = login("admin", "123456");
    }

    @Test
    @DisplayName("IL1. 已认证传承人被驳回认证时，ROLE_INHERITOR 安全降级为 ROLE_USER")
    void rejectCertifiedInheritorDemotesRoleToUser() throws Exception {
        String uname = "demote_" + (System.nanoTime() % 1000000);
        String userToken = registerAndLogin(uname);
        Long userId = findUserId(uname);

        JsonNode apply = call("POST", "/api/inheritor/apply", userToken,
                "{\"name\":\"降级测试传承人\",\"level\":2,\"region\":\"云南玉溪\",\"projectId\":1}");
        assertThat(apply.get("code").asInt()).isEqualTo(200);
        Long inhId = apply.get("data").asLong();

        assertThat(call("PUT", "/api/inheritor/" + inhId + "/audit?certStatus=1", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(roleCodeOf(userId)).isEqualTo(RoleConstants.INHERITOR);

        assertThat(call("PUT", "/api/inheritor/" + inhId + "/audit?certStatus=2", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(roleCodeOf(userId)).isEqualTo(RoleConstants.USER);

        call("DELETE", "/api/inheritor/" + inhId, adminToken, null);
    }

    @Test
    @DisplayName("IL2. 管理员关联传承人档案被驳回时，绝不降级 ROLE_ADMIN")
    void rejectAdminInheritorProfileNeverDemotesAdmin() throws Exception {
        Long adminUserId = findUserId("admin");
        IchInheritor inh = new IchInheritor();
        inh.setUserId(adminUserId);
        inh.setName("管理员测试档案-" + System.nanoTime());
        inh.setLevel(1);
        inh.setCertStatus(StatusConstants.CertStatus.CERTIFIED);
        inh.setViewCount(0);
        inheritorMapper.insert(inh);

        try {
            assertThat(call("PUT", "/api/inheritor/" + inh.getId() + "/audit?certStatus=2", adminToken, null)
                    .get("code").asInt()).isEqualTo(200);
            assertThat(roleCodeOf(adminUserId)).isEqualTo(RoleConstants.ADMIN);
        } finally {
            inheritorMapper.deleteById(inh.getId());
        }
    }

    @Test
    @DisplayName("IL3. 普通用户申请直接被驳回时保持 ROLE_USER；存在另一条已认证档案时不误降级")
    void rejectNormalUserAndMultiProfileGuard() throws Exception {
        String uname1 = "rejnorm_" + (System.nanoTime() % 1000000);
        String token1 = registerAndLogin(uname1);
        Long uid1 = findUserId(uname1);
        Long inh1 = call("POST", "/api/inheritor/apply", token1,
                "{\"name\":\"普通驳回\",\"level\":3,\"projectId\":1}").get("data").asLong();
        assertThat(call("PUT", "/api/inheritor/" + inh1 + "/audit?certStatus=2", adminToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(roleCodeOf(uid1)).isEqualTo(RoleConstants.USER);
        inheritorMapper.deleteById(inh1);

        String uname2 = "multi_" + (System.nanoTime() % 1000000);
        String token2 = registerAndLogin(uname2);
        Long uid2 = findUserId(uname2);
        Long primaryId = call("POST", "/api/inheritor/apply", token2,
                "{\"name\":\"双档案主\",\"level\":2,\"projectId\":1}").get("data").asLong();
        assertThat(call("PUT", "/api/inheritor/" + primaryId + "/audit?certStatus=1", adminToken, null)
                .get("code").asInt()).isEqualTo(200);

        IchInheritor extra = new IchInheritor();
        extra.setUserId(uid2);
        extra.setName("双档案副-" + System.nanoTime());
        extra.setLevel(2);
        extra.setCertStatus(StatusConstants.CertStatus.CERTIFIED);
        extra.setViewCount(0);
        inheritorMapper.insert(extra);

        try {
            assertThat(call("PUT", "/api/inheritor/" + primaryId + "/audit?certStatus=2", adminToken, null)
                    .get("code").asInt()).isEqualTo(200);
            assertThat(roleCodeOf(uid2)).isEqualTo(RoleConstants.INHERITOR);
        } finally {
            inheritorMapper.deleteById(primaryId);
            inheritorMapper.deleteById(extra.getId());
        }
    }

    @Test
    @DisplayName("IL4. 删除传承人档案级联清理 TARGET_INHERITOR(4) 收藏/点赞/评论，不误删其他 targetType")
    void deleteInheritorClearsOnlyInheritorInteractions() throws Exception {
        assertThat(StatusConstants.Interaction.TARGET_INHERITOR).isEqualTo(4);

        IchInheritor inh = new IchInheritor();
        inh.setName("删除级联测试传承人-" + System.nanoTime());
        inh.setLevel(2);
        inh.setCertStatus(StatusConstants.CertStatus.CERTIFIED);
        inh.setViewCount(0);
        inheritorMapper.insert(inh);
        Long inhId = inh.getId();

        String userToken = registerAndLogin("delinh_" + (System.nanoTime() % 1000000));
        assertThat(call("POST", "/api/interaction/favorite?targetType=4&targetId=" + inhId, userToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(call("POST", "/api/interaction/like?targetType=4&targetId=" + inhId, userToken, null)
                .get("code").asInt()).isEqualTo(200);
        assertThat(call("POST", "/api/interaction/comment", userToken,
                "{\"targetType\":4,\"targetId\":" + inhId + ",\"content\":\"传承人评论测试\"}")
                .get("code").asInt()).isEqualTo(200);

        Interaction otherTarget = new Interaction();
        otherTarget.setUserId(findUserId("user"));
        otherTarget.setTargetType(StatusConstants.Interaction.TARGET_PROJECT);
        otherTarget.setTargetId(inhId);
        otherTarget.setType(StatusConstants.Interaction.TYPE_LIKE);
        otherTarget.setParentId(0L);
        otherTarget.setLikeCount(0);
        otherTarget.setStatus(1);
        interactionMapper.insert(otherTarget);

        try {
            assertThat(countActiveInteractions(StatusConstants.Interaction.TARGET_INHERITOR, inhId))
                    .isEqualTo(3L);

            assertThat(call("DELETE", "/api/inheritor/" + inhId, adminToken, null)
                    .get("code").asInt()).isEqualTo(200);

            assertThat(countActiveInteractions(StatusConstants.Interaction.TARGET_INHERITOR, inhId))
                    .isZero();
            assertThat(interactionMapper.selectById(otherTarget.getId())).isNotNull();
        } finally {
            interactionMapper.deleteById(otherTarget.getId());
        }
    }

    @Test
    @DisplayName("IL5. 资讯收藏/取消收藏同步更新 cms_article.favorite_count 并映射到 CmsArticle.favoriteCount")
    void articleFavoriteUpdatesFavoriteCount() throws Exception {
        String userToken = registerAndLogin("artfav_" + (System.nanoTime() % 1000000));
        CmsArticle before = articleMapper.selectById(1L);
        assertThat(before).isNotNull();
        int initial = before.getFavoriteCount() == null ? 0 : before.getFavoriteCount();

        JsonNode favOn = call("POST", "/api/interaction/favorite?targetType=2&targetId=1", userToken, null);
        assertThat(favOn.get("code").asInt()).isEqualTo(200);
        assertThat(favOn.get("data").get("active").asBoolean()).isTrue();
        assertThat(articleMapper.selectById(1L).getFavoriteCount()).isEqualTo(initial + 1);

        JsonNode favOff = call("POST", "/api/interaction/favorite?targetType=2&targetId=1", userToken, null);
        assertThat(favOff.get("code").asInt()).isEqualTo(200);
        assertThat(favOff.get("data").get("active").asBoolean()).isFalse();
        assertThat(articleMapper.selectById(1L).getFavoriteCount()).isEqualTo(initial);
    }

    @Test
    @DisplayName("IL6. X-Refresh-Token 请求头可完成刷新与登出撤销，无需 URL query 参数")
    void refreshAndLogoutViaHeaderWork() throws Exception {
        String uname = "hdr_" + (System.nanoTime() % 1000000);
        call("POST", "/api/auth/register", null,
                "{\"username\":\"" + uname + "\",\"password\":\"Pass1234\"}");
        JsonNode loginResp = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + uname + "\",\"password\":\"Pass1234\"}");
        String access = loginResp.get("data").get("accessToken").asText();
        String refresh = loginResp.get("data").get("refreshToken").asText();

        MvcResult r1 = mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Refresh-Token", refresh))
                .andExpect(status().isOk()).andReturn();
        JsonNode refreshJson = om.readTree(r1.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(refreshJson.get("code").asInt()).isEqualTo(200);
        assertThat(refreshJson.get("data").get("accessToken").asText()).isNotBlank();

        MvcResult r2 = mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + access)
                        .header("X-Refresh-Token", refresh))
                .andExpect(status().isOk()).andReturn();
        JsonNode logoutJson = om.readTree(r2.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(logoutJson.get("code").asInt()).isEqualTo(200);

        MvcResult r3 = mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Refresh-Token", refresh))
                .andExpect(status().isOk()).andReturn();
        JsonNode afterLogout = om.readTree(r3.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(afterLogout.get("code").asInt()).isEqualTo(401);
    }

    private long countActiveInteractions(int targetType, Long targetId) {
        Long cnt = interactionMapper.selectCount(
                Wrappers.<Interaction>lambdaQuery()
                        .eq(Interaction::getTargetType, targetType)
                        .eq(Interaction::getTargetId, targetId));
        return cnt == null ? 0L : cnt;
    }

    private Long findUserId(String username) {
        SysUser u = userMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        assertThat(u).isNotNull();
        return u.getId();
    }

    private String roleCodeOf(Long userId) {
        SysUser u = userMapper.selectById(userId);
        assertThat(u).isNotNull();
        SysRole role = roleMapper.selectById(u.getRoleId());
        return role == null ? null : role.getRoleCode();
    }

    private JsonNode call(String method, String url, String token, String body) throws Exception {
        var req = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            case "DELETE" -> delete(url);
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

    private String registerAndLogin(String uname) throws Exception {
        JsonNode reg = call("POST", "/api/auth/register", null,
                "{\"username\":\"" + uname + "\",\"password\":\"Pass1234\"}");
        assertThat(reg.get("code").asInt()).isEqualTo(200);
        return login(uname, "Pass1234");
    }
}