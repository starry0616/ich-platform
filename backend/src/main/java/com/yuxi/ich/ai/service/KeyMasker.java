package com.yuxi.ich.ai.service;

/**
 * API Key 脱敏工具（纯静态，不做加解密）。
 *
 * <p>密钥仅保存在后端运行时内存，不落库、不写配置文件、不写日志；
 * 对外只暴露 {@code hasKey} 布尔与脱敏串，明文不离开服务层。
 */
public final class KeyMasker {

    private KeyMasker() {
    }

    /**
     * 生成脱敏展示串：保留前 3 后 4，中间以 * 替代；过短则整体掩码。
     * 包级可见以便单元测试覆盖。
     */
    static String mask(String plain) {
        if (plain == null || plain.isBlank()) {
            return "";
        }
        String s = plain.trim();
        if (s.length() <= 7) {
            return "*".repeat(Math.min(s.length(), 4));
        }
        return s.substring(0, 3) + "****" + s.substring(s.length() - 4);
    }
}
