package com.yuxi.ich.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 问答配置（说明书 4.7 节：模型可配置、可替换）。
 *
 * <p>默认离线模式：不调用外部大模型，直接基于检索到的知识切片
 * 拼装回答（可演示、零成本、不泄露数据）。接入真实模型时在后台填写
 * 服务商、接口地址与模型名；API Key 仅保存在后端运行时内存，不通过
 * 配置文件或环境变量持久化。接口兼容 OpenAI /chat/completions 的国产模型服务均可接入。
 */
@ConfigurationProperties(prefix = "ich.ai")
public class AiProperties {

    /** 是否启用外部大模型生成；false 时为离线模板回答 */
    private boolean enabled = false;

    /** 大模型接口地址（OpenAI 兼容） */
    private String baseUrl = "https://api.deepseek.com/v1";

    private String name = "deepseek-chat";

    /** 游客每分钟提问上限（未登录） */
    private int guestLimitPerMinute = 20;

    /** 检索返回的知识切片上限 */
    private int topK = 3;

    /** 无结果判定阈值（top_score 低于该值视为未命中） */
    private double minScore = 0.3;

    /** 传入模型的最近历史轮数（user/assistant 成对截断） */
    private int maxHistory = 4;

    /** 模型采样温度（低温保证回答忠于资料） */
    private double temperature = 0.3;

    /** 单次回答上限 token */
    private int maxTokens = 800;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getGuestLimitPerMinute() {
        return guestLimitPerMinute;
    }

    public void setGuestLimitPerMinute(int guestLimitPerMinute) {
        this.guestLimitPerMinute = guestLimitPerMinute;
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public double getMinScore() {
        return minScore;
    }

    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }

    public int getMaxHistory() {
        return maxHistory;
    }

    public void setMaxHistory(int maxHistory) {
        this.maxHistory = maxHistory;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }
}
