package com.yuxi.ich.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流组件（2026-12 答辩前加固）。
 *
 * <p>双维度限流：同一账号 5 分钟内 5 次失败后锁定 15 分钟，
 * 同一 IP 15 分钟内 20 次失败后限流 15 分钟。
 * 均为进程内内存实现，重启即清空；不依赖 Redis，与项目整体内存方案一致。
 *
 * <p><b>注意</b>：本组件仅做登录防护，不改变现有的 AI 问答限流（{@code AiRateLimiter}）
 * 和令牌黑名单（{@code TokenBlacklist}）的实现。
 */
@Component
public class LoginRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimiter.class);

    /** 账号维度：最大失败次数 */
    private static final int MAX_ACCOUNT_FAILURES = 5;
    /** 账号维度：失败窗口（分钟） */
    private static final long ACCOUNT_WINDOW_MINUTES = 5;
    /** 账号维度：锁定时间（分钟） */
    private static final long ACCOUNT_LOCK_MINUTES = 15;

    /** IP 维度：最大失败次数 */
    private static final int MAX_IP_FAILURES = 20;
    /** IP 维度：失败窗口（分钟） */
    private static final long IP_WINDOW_MINUTES = 15;
    /** IP 维度：限流时间（分钟） */
    private static final long IP_BAN_MINUTES = 15;

    /** 账号失败记录：username -> [timestamp, timestamp, ...] */
    private final ConcurrentHashMap<String, AccountFailRecord> accountFails = new ConcurrentHashMap<>();
    /** IP 失败记录：ip -> [timestamp, timestamp, ...] */
    private final ConcurrentHashMap<String, IpFailRecord> ipFails = new ConcurrentHashMap<>();

    public LoginRateLimiter() {
        // 每 5 分钟清理一次过期记录，避免内存泄漏
        Thread cleanup = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(5 * 60 * 1000L);
                    evictExpired();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "login-limiter-cleanup");
        cleanup.setDaemon(true);
        cleanup.start();
    }

    /**
     * 登录前检查：是否被锁定/限流。被锁定返回原因描述，正常返回 null。
     */
    public String checkBeforeLogin(String username, String clientIp) {
        // 检查账号锁定
        AccountFailRecord afr = accountFails.get(username);
        if (afr != null && afr.lockedUntil != null) {
            if (Instant.now().isBefore(afr.lockedUntil)) {
                long remain = (afr.lockedUntil.getEpochSecond() - Instant.now().getEpochSecond()) / 60 + 1;
                log.warn("账号登录锁定中 username={} 剩余约{}分钟", username, remain);
                return "登录失败次数过多，账号已锁定，请 " + remain + " 分钟后重试";
            }
            // 锁定已过期，清除
            accountFails.remove(username);
        }

        // 检查 IP 限流
        IpFailRecord ifr = ipFails.get(clientIp);
        if (ifr != null && ifr.bannedUntil != null) {
            if (Instant.now().isBefore(ifr.bannedUntil)) {
                long remain = (ifr.bannedUntil.getEpochSecond() - Instant.now().getEpochSecond()) / 60 + 1;
                log.warn("IP 登录限流中 ip={} 剩余约{}分钟", clientIp, remain);
                return "当前网络登录请求过于频繁，请 " + remain + " 分钟后重试";
            }
            ipFails.remove(clientIp);
        }

        return null;
    }

    /**
     * 登录成功后清除对应账号的失败记录（不影响 IP 维度统计，IP 仍然维护全局限流）。
     */
    public void onLoginSuccess(String username) {
        accountFails.remove(username);
    }

    /**
     * 登录失败后记录。自动判断是否需要锁定/限流。
     */
    public void onLoginFailure(String username, String clientIp) {
        Instant now = Instant.now();
        Instant windowStart = now.minusSeconds(ACCOUNT_WINDOW_MINUTES * 60);

        // 账号维度
        AccountFailRecord afr = accountFails.computeIfAbsent(username, k -> new AccountFailRecord());
        synchronized (afr) {
            afr.timestamps.add(now);
            // 只保留窗口内的记录
            afr.timestamps.removeIf(t -> t.isBefore(windowStart));
            if (afr.timestamps.size() >= MAX_ACCOUNT_FAILURES) {
                afr.lockedUntil = now.plusSeconds(ACCOUNT_LOCK_MINUTES * 60);
                afr.timestamps.clear();
                log.warn("账号登录锁定 username={} 锁定至 {}", username, afr.lockedUntil);
            }
        }

        // IP 维度
        Instant ipWindowStart = now.minusSeconds(IP_WINDOW_MINUTES * 60);
        IpFailRecord ifr = ipFails.computeIfAbsent(clientIp, k -> new IpFailRecord());
        synchronized (ifr) {
            ifr.timestamps.add(now);
            ifr.timestamps.removeIf(t -> t.isBefore(ipWindowStart));
            if (ifr.timestamps.size() >= MAX_IP_FAILURES) {
                ifr.bannedUntil = now.plusSeconds(IP_BAN_MINUTES * 60);
                ifr.timestamps.clear();
                log.warn("IP 登录限流 ip={} 限流至 {}", clientIp, ifr.bannedUntil);
            }
        }
    }

    private void evictExpired() {
        Instant now = Instant.now();
        accountFails.entrySet().removeIf(e -> {
            AccountFailRecord r = e.getValue();
            return r.lockedUntil == null || now.isAfter(r.lockedUntil);
        });
        ipFails.entrySet().removeIf(e -> {
            IpFailRecord r = e.getValue();
            return r.bannedUntil == null || now.isAfter(r.bannedUntil);
        });
    }

    // ---- 内部记录类型 ----

    private static class AccountFailRecord {
        final java.util.List<Instant> timestamps = new java.util.ArrayList<>();
        Instant lockedUntil;
    }

    private static class IpFailRecord {
        final java.util.List<Instant> timestamps = new java.util.ArrayList<>();
        Instant bannedUntil;
    }
}
