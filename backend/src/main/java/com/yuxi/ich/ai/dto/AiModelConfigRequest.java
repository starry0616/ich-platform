package com.yuxi.ich.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 后台保存 AI 模型配置请求（管理员）。
 *
 * <p>安全约定：{@code apiKey} 留空表示不修改已有内存密钥；传入新值才覆盖内存中的 Key。
 * Key 不入库、不写配置文件、不写日志；出参 {@link AiModelConfigView} 不包含任何明文密钥字段。
 */
public class AiModelConfigRequest {

    /** 服务商标识：glm / siliconflow / custom */
    @NotBlank(message = "请选择服务商")
    @Size(max = 32, message = "服务商标识过长")
    private String provider;

    /** 自定义 OpenAI 兼容接口地址（预设服务商可留空，使用默认地址） */
    @Size(max = 255, message = "接口地址过长")
    private String baseUrl;

    /** 模型名称 */
    @Size(max = 100, message = "模型名称过长")
    private String modelName;

    /** 新的 API Key；留空表示保留已有密钥，不覆盖 */
    @Size(max = 200, message = "API Key 长度异常")
    private String apiKey;

    /** 是否启用外部模型；false 走离线模板 */
    private Boolean enabled;

    /** 采样温度 0—1 */
    @Min(value = 0, message = "温度不能小于 0")
    @Max(value = 1, message = "温度不能大于 1")
    private Double temperature;

    /** 单次回答 token 上限 */
    @Min(value = 1, message = "token 上限过小")
    @Max(value = 4096, message = "token 上限过大")
    private Integer maxTokens;

    /** 传入模型的最近历史轮数 */
    @Min(value = 0, message = "历史轮数不能为负")
    @Max(value = 20, message = "历史轮数过大")
    private Integer maxHistory;

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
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

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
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
}
