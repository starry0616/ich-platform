package com.yuxi.ich.ai.dto;

import java.time.LocalDateTime;

/**
 * AI 模型配置脱敏出参（管理员后台回显）。
 *
 * <p>本类物理上不声明明文 API Key 字段；仅返回脱敏串 {@code keyMasked} 与
 * {@code hasKey} 布尔，从类型层面杜绝密钥序列化到前端。
 */
public class AiModelConfigView {

    private String providerCode;
    private String providerLabel;
    private String baseUrl;
    private String modelName;
    private boolean enabled;
    /** 数据库是否已保存过配置记录；false 表示当前使用环境变量默认值 */
    private boolean configured;
    /** 是否已配置密钥（不回显内容） */
    private boolean hasKey;
    /** 脱敏展示串 */
    private String keyMasked;
    private Double temperature;
    private Integer maxTokens;
    private Integer maxHistory;
    private String lastTestStage;
    private String lastTestMessage;
    private LocalDateTime lastTestTime;
    private String offlineHint;

    public String getProviderCode() {
        return providerCode;
    }

    public void setProviderCode(String providerCode) {
        this.providerCode = providerCode;
    }

    public String getProviderLabel() {
        return providerLabel;
    }

    public void setProviderLabel(String providerLabel) {
        this.providerLabel = providerLabel;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isConfigured() {
        return configured;
    }

    public void setConfigured(boolean configured) {
        this.configured = configured;
    }

    public boolean isHasKey() {
        return hasKey;
    }

    public void setHasKey(boolean hasKey) {
        this.hasKey = hasKey;
    }

    public String getKeyMasked() {
        return keyMasked;
    }

    public void setKeyMasked(String keyMasked) {
        this.keyMasked = keyMasked;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public Integer getMaxHistory() {
        return maxHistory;
    }

    public void setMaxHistory(Integer maxHistory) {
        this.maxHistory = maxHistory;
    }

    public String getLastTestStage() {
        return lastTestStage;
    }

    public void setLastTestStage(String lastTestStage) {
        this.lastTestStage = lastTestStage;
    }

    public String getLastTestMessage() {
        return lastTestMessage;
    }

    public void setLastTestMessage(String lastTestMessage) {
        this.lastTestMessage = lastTestMessage;
    }

    public LocalDateTime getLastTestTime() {
        return lastTestTime;
    }

    public void setLastTestTime(LocalDateTime lastTestTime) {
        this.lastTestTime = lastTestTime;
    }

    public String getOfflineHint() {
        return offlineHint;
    }

    public void setOfflineHint(String offlineHint) {
        this.offlineHint = offlineHint;
    }
}
