package com.yuxi.ich.common.util;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 客户端 IP 解析（登录限流与 AI 游客限流共用，保证两处口径一致）。
 *
 * <p><b>安全约束</b>：
 * <ul>
 *   <li>默认不信任任何代理，只使用 {@code request.getRemoteAddr()}；</li>
 *   <li>仅当 {@code ich.proxy.trust=true} 且直接连接方落在
 *       {@code ich.proxy.trusted} 白名单内时，才读取 X-Forwarded-For；</li>
 *   <li>X-Forwarded-For 从右向左取第一个“非可信代理”的合法 IP，
 *       避免客户端伪造链首地址绕过限流；</li>
 *   <li>空值、非法格式、非法 IP 一律忽略并回退到 remoteAddr，
 *       绝不把任意请求头内容直接当作客户端 IP。</li>
 * </ul>
 */
@Component
public class ClientIpUtils {

    private static final Logger log = LoggerFactory.getLogger(ClientIpUtils.class);

    /** 无法获取 remoteAddr 时的兜底键：保证限流仍然生效，而不是因 key 为空被跳过 */
    private static final String UNKNOWN = "unknown";

    private final boolean trustProxy;
    private final Set<String> trustedProxies;

    public ClientIpUtils(@Value("${ich.proxy.trust:false}") boolean trustProxy,
                         @Value("${ich.proxy.trusted:}") String trustedProxies) {
        this.trustProxy = trustProxy;
        this.trustedProxies = parseTrustedProxies(trustedProxies);
        if (trustProxy && this.trustedProxies.isEmpty()) {
            log.warn("ich.proxy.trust=true 但未配置 ich.proxy.trusted，所有请求仍按 remoteAddr 处理");
        }
    }

    /** 解析客户端 IP；永不返回 null。 */
    public String resolve(HttpServletRequest request) {
        String remote = normalizeIp(request.getRemoteAddr());
        if (remote == null) {
            remote = UNKNOWN;
        }
        if (!trustProxy || !trustedProxies.contains(remote)) {
            return remote;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) {
            return remote;
        }
        String[] hops = forwarded.split(",");
        // 从右向左：最右侧是最近一跳，跳过可信代理，取第一个合法且非可信的地址
        for (int i = hops.length - 1; i >= 0; i--) {
            String candidate = normalizeIp(hops[i]);
            if (candidate == null) {
                continue;
            }
            if (!trustedProxies.contains(candidate)) {
                return candidate;
            }
        }
        return remote;
    }

    private static Set<String> parseTrustedProxies(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String ip = normalizeIp(part);
            if (ip == null) {
                if (!part.isBlank()) {
                    log.warn("忽略非法的可信代理配置项：{}", part.trim());
                }
                continue;
            }
            result.add(ip);
        }
        return Collections.unmodifiableSet(result);
    }

    /** 严格规范化 IP 字面量；非法返回 null。不做 DNS 解析。 */
    static String normalizeIp(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        // [IPv6] 形式
        if (s.length() > 1 && s.startsWith("[") && s.endsWith("]")) {
            s = s.substring(1, s.length() - 1);
        }
        if (s.indexOf(':') < 0) {
            return isIpv4(s) ? s : null;
        }
        // 含冒号时才按 IPv6 解析：Java 对含冒号的字面量不会触发 DNS 查询
        try {
            InetAddress addr = InetAddress.getByName(s);
            if (addr instanceof Inet4Address || addr instanceof Inet6Address) {
                // 形如 ::ffff:1.2.3.4 的映射地址归一为 IPv4
                return addr.getHostAddress();
            }
        } catch (UnknownHostException e) {
            return null;
        }
        return null;
    }

    private static boolean isIpv4(String s) {
        String[] parts = s.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                char c = part.charAt(i);
                if (c < '0' || c > '9') {
                    return false;
                }
            }
            if (Integer.parseInt(part) > 255) {
                return false;
            }
        }
        return true;
    }
}