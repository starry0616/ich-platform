package com.yuxi.ich.security;

import com.yuxi.ich.user.entity.SysUser;
import com.yuxi.ich.user.mapper.SysUserMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器。
 *
 * <p>从请求头解析令牌 → 校验有效性 → 查库验证用户状态 → 写入 SecurityContext。
 * 令牌缺失或无效时不做处理，直接放行给后续的过滤器链，
 * 由 Spring Security 按接口的鉴权规则决定是否拒绝（返回 401）。
 *
 * <p>2026-12 答辩前加固：增加用户状态实时校验，被禁用账号的旧令牌立即失效。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklist tokenBlacklist;
    private final SysUserMapper userMapper;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider,
                                   TokenBlacklist tokenBlacklist,
                                   SysUserMapper userMapper) {
        this.tokenProvider = tokenProvider;
        this.tokenBlacklist = tokenBlacklist;
        this.userMapper = userMapper;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(tokenProvider.getHeaderName());
        String token = tokenProvider.resolveToken(header);

        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            if (tokenBlacklist.contains(token)) {
                log.debug("令牌已加入黑名单，忽略");
            } else {
                LoginUser user = tokenProvider.toLoginUser(token);
                if (user != null && user.getUserId() != null) {
                    // 查库验证用户状态：被禁用的账号令牌立即失效
                    SysUser dbUser = userMapper.selectById(user.getUserId());
                    if (dbUser == null || (dbUser.getStatus() != null && dbUser.getStatus() == 0)) {
                        log.debug("用户不存在或已禁用 userId={}", user.getUserId());
                        chain.doFilter(request, response);
                        return;
                    }
                    List<SimpleGrantedAuthority> authorities = user.getAuthorities().stream()
                            .map(SimpleGrantedAuthority::new)
                            .toList();
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(user, null, authorities);
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }
        chain.doFilter(request, response);
    }
}