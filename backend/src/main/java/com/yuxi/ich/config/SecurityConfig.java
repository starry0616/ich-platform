package com.yuxi.ich.config;

import com.yuxi.ich.security.JwtAuthenticationFilter;
import com.yuxi.ich.security.SecurityHandlers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security 配置。
 *
 * <p>核心约定：
 * <ul>
 *   <li>无状态：不创建 Session，身份完全依赖 JWT</li>
 *   <li>CSRF 关闭：令牌放在请求头而非 Cookie，天然不受 CSRF 影响</li>
 *   <li>公开接口显式放行，其余一律需要认证</li>
 *   <li>细粒度权限由 {@code @PreAuthorize} 在 Controller 上声明</li>
 * </ul>
 */
@Configuration
@EnableMethodSecurity   // 开启 @PreAuthorize
public class SecurityConfig {

    /**
     * 无需登录即可访问的路径。
     *
     * <p><b>踩过的坑</b>：Spring Security 的 Ant 风格通配符中，
     * 单个 {@code *} 只匹配<b>一层</b>路径段。例如 {@code /api/article/*}
     * 能匹配 {@code /api/article/1}，但<b>匹配不到</b> {@code /api/article/detail/1}，
     * 后者会落到 anyRequest().authenticated() 而返回 401。
     * 因此凡是超过两层的公开接口，都要显式写出或用 {@code /**} 覆盖。
     *
     * <p><b>安全纵深防御</b>（2026-12 答辩前加固）：为防止公开接口的路径模式被误用于写操作（PUT/DELETE），
     * 将路径按 HTTP 方法拆分——只读接口仅放行 GET，认证接口仅放行 POST，AI 问答入口单独放行 POST。
     * 控制器上的 {@code @PreAuthorize} 与业务层 {@code SecurityUtils} 提供第二层保护。
     */

    /** 只读公开路径 —— 仅放行 GET */
    private static final String[] PUBLIC_GET_PATHS = {
            // 非遗项目（列表、热门、统计、详情）
            "/api/project/list",
            "/api/project/hot",
            "/api/project/stats/**",
            "/api/project/*",
            // 非遗类别
            "/api/category/**",
            // 传承人（列表、详情）
            "/api/inheritor/list",
            "/api/inheritor/*",
            // 文化资讯（列表、分类、详情、相关推荐）
            "/api/article/list",
            "/api/article/categories",
            "/api/article/detail/**",
            "/api/article/related",
            "/api/article/*",
            // 活动（列表、详情）
            "/api/activity/list",
            "/api/activity/*",
            // 互动（仅评论列表公开）
            "/api/interaction/comments",
            "/api/interaction/comments/**",
            // AI 问答（refs、status 为公开只读）
            "/api/ai/chat/*/refs",
            "/api/ai/status",
            // 前台统计概览
            "/api/stats/overview",
            // 首页推荐位
            "/api/banner/list",
            // 本地上传文件的静态资源
            "/api/media/file/**",
            "/uploads/**",
    };

    /** 认证接口 —— POST 无需事先持有令牌 */
    private static final String[] PUBLIC_AUTH_PATHS = {
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
    };

    /** 全方法公开（内部 API 前缀、错误页、favicon） */
    private static final String[] PUBLIC_ALL_PATHS = {
            "/api/public/**",
            "/error",
            "/favicon.ico",
    };

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final SecurityHandlers.JsonAuthenticationEntryPoint authenticationEntryPoint;
    private final SecurityHandlers.JsonAccessDeniedHandler accessDeniedHandler;

    /** 生产前端精确 Origin（逗号分隔）；留空回退开发默认本地来源 */
    @Value("${ich.cors.origins:}")
    private String configuredOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          SecurityHandlers.JsonAuthenticationEntryPoint authenticationEntryPoint,
                          SecurityHandlers.JsonAccessDeniedHandler accessDeniedHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        // 预检请求放行
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 只读公开接口 — 仅 GET
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        // 认证接口 — POST
                        .requestMatchers(HttpMethod.POST, PUBLIC_AUTH_PATHS).permitAll()
                        // AI 问答入口 — POST（游客可用，限流在 AiRateLimiter）
                        .requestMatchers(HttpMethod.POST, "/api/ai/chat").permitAll()
                        // 全方法公开（内部前缀、错误页、favicon）
                        .requestMatchers(PUBLIC_ALL_PATHS).permitAll()
                        // 后台管理接口仅管理员
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // 其余需要登录
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** 密码加密器：BCrypt 加盐哈希，不可逆 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 跨域配置。
     *
     * <p>开发默认放行本地前端（localhost/127.0.0.1 任意端口）；生产通过环境变量
     * {@code ICH_CORS_ORIGINS}（逗号分隔的精确 Origin，如 https://admin.example.com）
     * 注入，此时使用精确 allowedOrigins，不再使用通配。{@code allowCredentials=true}
     * 时不得使用 {@code *} 任意来源。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        return buildCorsSource(configuredOrigins);
    }

    /**
     * 按配置来源构建 CORS（独立为可测方法）。
     *
     * <p>开发默认放行本地前端（localhost/127.0.0.1 任意端口）；生产通过环境变量
     * {@code ICH_CORS_ORIGINS}（逗号分隔的精确 Origin，如 https://admin.example.com）
     * 注入，此时使用精确 allowedOrigins，不再使用通配。{@code allowCredentials=true}
     * 时不得使用 {@code *} 任意来源。
     */
    public CorsConfigurationSource buildCorsSource(String configuredOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        if (configuredOrigins != null && !configuredOrigins.isBlank()) {
            List<String> origins = Arrays.stream(configuredOrigins.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            if (!origins.isEmpty()) {
                config.setAllowedOrigins(origins);
            } else {
                config.setAllowedOriginPatterns(List.of(
                        "http://localhost:*", "http://127.0.0.1:*"));
            }
        } else {
            config.setAllowedOriginPatterns(List.of(
                    "http://localhost:*", "http://127.0.0.1:*"));
        }
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
