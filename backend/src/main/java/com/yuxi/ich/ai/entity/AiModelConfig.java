package com.yuxi.ich.ai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuxi.ich.common.entity.BaseEntity;

import java.time.LocalDateTime;

/**
 * AI 模型运行时配置表（ai_model_config，后台模型管理）。
 *
 * <p>单行记录：保存后由 {@code AiModelConfigService} 刷新内存快照，运行时生效，
 * 无需重启后端。API Key 不入库，仅保存在后端运行时内存；本实体不映射任何密钥列。
 */
@TableName("ai_model_config")
public class AiModelConfig extends BaseEntity {

    /** 服务商标识：glm / siliconflow / custom */
    private String providerCode;

    /** OpenAI 兼容接口地址 */
    private String baseUrl;

    /** 模型名称 */
    private String modelName;

    /** 0 停用（离线模板），1 启用外部模型 */
    private Integer enabled;

    /** 采样温度 */
    private Double temperature;

    /** 单次回答 token 上限 */
    private Integer maxTokens;

    /** 传入模型的最近历史轮数 */
    private Integer maxHistory;

    /** 最近一次连接测试分类 */
    private String lastTestStage;

    /** 最近一次连接测试安全说明 */
    private String lastTestMessage;

    /** 最近一次连接测试时间 */
    private LocalDateTime lastTestTime;

    /** 最后修改管理员 id */
    private Long updateBy;

    public String getProviderCode() {
        return providerCode;
    }

    public void setProviderCode(String providerCode) {
        this.providerCode = providerCode;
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

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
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

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }
}
