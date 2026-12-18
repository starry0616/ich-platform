package com.yuxi.ich.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuxi.ich.admin.service.AuditLogService;
import com.yuxi.ich.ai.config.AiProperties;
import com.yuxi.ich.ai.dto.AiModelConfigRequest;
import com.yuxi.ich.ai.dto.AiModelConfigView;
import com.yuxi.ich.ai.entity.AiModelConfig;
import com.yuxi.ich.ai.mapper.AiModelConfigMapper;
import com.yuxi.ich.common.exception.BizException;
import com.yuxi.ich.common.response.ResultCode;
import com.yuxi.ich.security.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 模型运行时配置服务（后台模型管理）。
 *
 * <p>非敏感配置（服务商、地址、模型名、启停、温度、token 上限、历史轮数）入库持久化；
 * <b>API Key 仅保存在运行时内存快照中</b>，不写入数据库、配置文件或日志，不回显前端。
 * 后端重启后内存 Key 自动清空，需管理员在后台重新填写。
 *
 * <p>安全约定：
 * <ul>
 *   <li>明文 Key 只存在于内存快照，模型调用链路从快照读取，不离开本服务层；</li>
 *   <li>出参仅返回 {@code hasKey} 布尔与脱敏串 {@code keyMasked}，类型层面不声明明文字段；</li>
 *   <li>连接测试失败不覆盖原有可用配置，仅回写最近测试状态。</li>
 * </ul>
 */
@Service
public class AiModelConfigService {

    private static final Logger log = LoggerFactory.getLogger(AiModelConfigService.class);

    private final AiModelConfigMapper mapper;
    private final AiProperties properties;
    private final AuditLogService auditLogService;

    /** 内存快照：volatile 保证多线程可见；保存 / 启停 / 清除后整体替换 */
    private volatile Snapshot snapshot;

    public AiModelConfigService(AiModelConfigMapper mapper,
                                AiProperties properties, AuditLogService auditLogService) {
        this.mapper = mapper;
        this.properties = properties;
        this.auditLogService = auditLogService;
        this.snapshot = Snapshot.defaults(properties);
    }

    @jakarta.annotation.PostConstruct
    public void init() {
        refresh();
    }

    /** 供模型调用链路读取当前生效配置（明文 Key 不离开本服务层）。 */
    public Snapshot getSnapshot() {
        return snapshot;
    }

    // ==================== 后台管理 ====================

    /** 读取当前配置的脱敏视图。 */
    public AiModelConfigView currentView() {
        Snapshot s = snapshot;
        AiModelConfigView view = new AiModelConfigView();
        view.setProviderCode(s.providerCode);
        view.setProviderLabel(labelOf(s.providerCode));
        view.setBaseUrl(s.baseUrl);
        view.setModelName(s.modelName);
        view.setEnabled(s.enabled);
        view.setConfigured(s.configured);
        view.setHasKey(s.apiKey != null && !s.apiKey.isBlank());
        view.setKeyMasked(KeyMasker.mask(s.apiKey));
        view.setTemperature(s.temperature);
        view.setMaxTokens(s.maxTokens);
        view.setMaxHistory(s.maxHistory);
        view.setOfflineHint(s.enabled
                ? "当前由大模型结合知识库资料生成回答"
                : "当前为知识库离线模式，回答基于已审核资料模板整理");
        AiModelConfig record = loadRecord();
        if (record != null) {
            view.setLastTestStage(record.getLastTestStage());
            view.setLastTestMessage(record.getLastTestMessage());
            view.setLastTestTime(record.getLastTestTime());
        }
        return view;
    }

    /**
     * 保存 / 更新模型配置。
     *
     * <p>API Key：请求非空则覆盖内存中的 Key；留空保留当前内存 Key。Key 不入库。
     *
     * @return 保存后的脱敏视图
     */
    @Transactional(rollbackFor = Exception.class)
    public AiModelConfigView save(AiModelConfigRequest req) {
        AiConnectionTester.Provider provider = AiConnectionTester.resolveProvider(req.getProvider());
        if (provider == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "不支持的服务商");
        }

        // 地址解析：预设取枚举固定地址；自定义地址走通用 SSRF 校验
        String baseUrl;
        String defaultModel = provider.defaultModel();
        if (provider == AiConnectionTester.Provider.CUSTOM) {
            baseUrl = stripTrailingSlash(req.getBaseUrl() == null ? "" : req.getBaseUrl().trim());
            String validateError = AiConnectionTester.genericValidateBaseUrl(baseUrl);
            if (validateError != null) {
                throw new BizException(ResultCode.PARAM_ERROR, validateError);
            }
        } else {
            baseUrl = provider.baseUrl();
        }
        String modelName = (req.getModelName() == null || req.getModelName().isBlank())
                ? defaultModel : req.getModelName().trim();

        // 密钥仅存内存：非空覆盖，留空保留当前内存 Key；不写入数据库
        String memoryKey;
        if (req.getApiKey() == null || req.getApiKey().isBlank()) {
            memoryKey = snapshot == null ? null : snapshot.getApiKey();
        } else {
            memoryKey = req.getApiKey().trim();
        }

        boolean enabled = req.getEnabled() != null && req.getEnabled();
        Double temperature = req.getTemperature() != null ? req.getTemperature() : properties.getTemperature();
        Integer maxTokens = req.getMaxTokens() != null ? req.getMaxTokens() : properties.getMaxTokens();
        Integer maxHistory = req.getMaxHistory() != null ? req.getMaxHistory() : properties.getMaxHistory();

        AiModelConfig record = loadRecord();
        if (record == null) {
            record = new AiModelConfig();
        }
        record.setProviderCode(provider.code());
        record.setBaseUrl(baseUrl);
        record.setModelName(modelName);
        record.setEnabled(enabled ? 1 : 0);
        record.setTemperature(temperature);
        record.setMaxTokens(maxTokens);
        record.setMaxHistory(maxHistory);
        record.setUpdateBy(SecurityUtils.getUserIdOrNull());

        if (record.getId() == null) {
            mapper.insert(record);
        } else {
            mapper.updateById(record);
        }

        this.snapshot = snapshotFromRecord(loadRecord(), memoryKey);
        auditLogService.record(AuditLogService.TARGET_AI_CONFIG, record.getId(),
                AuditLogService.ACTION_OTHER,
                "更新模型配置：服务商=" + provider.code() + "，模型=" + modelName
                        + "，启用=" + enabled + (req.getApiKey() == null || req.getApiKey().isBlank()
                        ? "，密钥未变更" : "，密钥已更新（仅内存保存）"));
        return currentView();
    }

    /**
     * 清除当前运行时内存中的 API Key。
     *
     * <p>仅移除内存密钥，保留服务商、地址、模型名等非敏感配置；清除后模型调用因无 Key
     * 自动降级离线回答。数据库中不保存任何密钥内容，无需清理持久化数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public void clearKey() {
        AiModelConfig record = loadRecord();
        this.snapshot = snapshotFromRecord(record, null);
        auditLogService.record(AuditLogService.TARGET_AI_CONFIG,
                record == null ? null : record.getId(),
                AuditLogService.ACTION_OTHER,
                "清除 API Key：密钥已从运行时内存移除，重启后需重新填写");
    }

    /** 启用 / 停用外部模型（停用即回离线模板）。 */
    @Transactional(rollbackFor = Exception.class)
    public void setEnabled(boolean enabled) {
        AiModelConfig record = loadRecord();
        if (record == null) {
            record = new AiModelConfig();
            record.setProviderCode(propertiesIsEnabledDefaultProvider());
            record.setBaseUrl(properties.getBaseUrl());
            record.setModelName(properties.getName());
            record.setEnabled(enabled ? 1 : 0);
            record.setTemperature(properties.getTemperature());
            record.setMaxTokens(properties.getMaxTokens());
            record.setMaxHistory(properties.getMaxHistory());
            record.setUpdateBy(SecurityUtils.getUserIdOrNull());
            mapper.insert(record);
        } else {
            record.setEnabled(enabled ? 1 : 0);
            record.setUpdateBy(SecurityUtils.getUserIdOrNull());
            mapper.updateById(record);
        }
        refresh();
        auditLogService.record(AuditLogService.TARGET_AI_CONFIG, record.getId(),
                AuditLogService.ACTION_OTHER, "切换模型启用状态：启用=" + enabled);
    }

    /** 回写最近一次连接测试结果；不覆盖服务商、地址、模型、密钥与启用状态。 */
    @Transactional(rollbackFor = Exception.class)
    public void recordTestResult(String stage, String message, String model) {
        AiModelConfig record = loadRecord();
        if (record == null) {
            return;
        }
        record.setLastTestStage(stage);
        record.setLastTestMessage(message);
        record.setLastTestTime(LocalDateTime.now());
        mapper.updateById(record);
    }

    /** 预设服务商清单（含默认地址 / 默认模型），供后台下拉。 */
    public List<Map<String, Object>> listProviders() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (AiConnectionTester.Provider p : AiConnectionTester.Provider.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", p.code());
            item.put("label", p.label());
            item.put("baseUrl", p.baseUrl());
            item.put("defaultModel", p.defaultModel());
            list.add(item);
        }
        return list;
    }

    // ==================== 内部实现 ====================

    /**
     * 重新从数据库加载非敏感配置并重建快照；内存中的 Key 予以保留，不从数据库恢复。
     * 后端重启时内存 Key 初始即为空，因此重启后不会从任何持久化渠道还原密钥。
     */
    public synchronized void refresh() {
        String memoryKey = this.snapshot == null ? null : this.snapshot.getApiKey();
        this.snapshot = snapshotFromRecord(loadRecord(), memoryKey);
    }

    /** 由数据库记录（可为空）与指定内存 Key 构建快照。 */
    private Snapshot snapshotFromRecord(AiModelConfig record, String memoryKey) {
        if (record == null) {
            Snapshot d = Snapshot.defaults(properties);
            d.apiKey = memoryKey;
            return d;
        }
        Snapshot s = new Snapshot();
        s.configured = true;
        s.providerCode = record.getProviderCode();
        s.baseUrl = record.getBaseUrl();
        s.modelName = record.getModelName();
        s.temperature = record.getTemperature() != null ? record.getTemperature() : properties.getTemperature();
        s.maxTokens = record.getMaxTokens() != null ? record.getMaxTokens() : properties.getMaxTokens();
        s.maxHistory = record.getMaxHistory() != null ? record.getMaxHistory() : properties.getMaxHistory();
        s.enabled = record.getEnabled() != null && record.getEnabled() == 1;
        s.apiKey = memoryKey;
        return s;
    }

    private AiModelConfig loadRecord() {
        return mapper.selectOne(Wrappers.<AiModelConfig>lambdaQuery()
                .eq(AiModelConfig::getDeleted, 0)
                .last("LIMIT 1"));
    }

    private String propertiesIsEnabledDefaultProvider() {
        return AiConnectionTester.Provider.GLM.code();
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String labelOf(String code) {
        AiConnectionTester.Provider p = AiConnectionTester.resolveProvider(code);
        return p != null ? p.label() : code;
    }

    /** 内存快照（调用链路只读；明文 Key 不向外暴露）。 */
    public static class Snapshot {
        private boolean enabled;
        private String providerCode;
        private String baseUrl;
        private String modelName;
        private String apiKey;
        private double temperature;
        private int maxTokens;
        private int maxHistory;
        private boolean configured;

        public static Snapshot defaults(AiProperties p) {
            Snapshot s = new Snapshot();
            s.enabled = p.isEnabled();
            s.providerCode = AiConnectionTester.Provider.GLM.code();
            s.baseUrl = p.getBaseUrl();
            s.modelName = p.getName();
            // 默认不携带任何密钥：密钥只能由管理员在后台运行时填写，仅存内存
            s.apiKey = null;
            s.temperature = p.getTemperature();
            s.maxTokens = p.getMaxTokens();
            s.maxHistory = p.getMaxHistory();
            s.configured = false;
            return s;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public String getProviderCode() {
            return providerCode;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public String getModelName() {
            return modelName;
        }

        public String getApiKey() {
            return apiKey;
        }

        public double getTemperature() {
            return temperature;
        }

        public int getMaxTokens() {
            return maxTokens;
        }

        public int getMaxHistory() {
            return maxHistory;
        }

        public boolean isConfigured() {
            return configured;
        }
    }
}
