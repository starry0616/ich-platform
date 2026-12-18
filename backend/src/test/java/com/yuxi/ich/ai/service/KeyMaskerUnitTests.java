package com.yuxi.ich.ai.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * API Key 脱敏纯单元测试（不启动 Spring、不连数据库）。
 */
@DisplayName("AI 密钥脱敏")
class KeyMaskerUnitTests {

    @Test
    @DisplayName("K1. 脱敏保留前 3 后 4，中间掩码")
    void maskKeepsPrefixAndSuffix() {
        assertThat(KeyMasker.mask("sk-abcdef1234567890")).isEqualTo("sk-****7890");
        assertThat(KeyMasker.mask("")).isEmpty();
        assertThat(KeyMasker.mask(null)).isEmpty();
    }

    @Test
    @DisplayName("K2. 过短密钥整体掩码，不暴露首尾")
    void shortKeyFullyMasked() {
        assertThat(KeyMasker.mask("abc123")).isEqualTo("****");
        assertThat(KeyMasker.mask("ab")).isEqualTo("**");
    }
}
