package com.yuxi.ich.ai.dto;

import java.util.List;

/**
 * AI 问答响应（接口 43）。
 *
 * <p>设计文档 4.7.2 描述 SSE 流式输出；本实现为保持接口简单与
 * 前后端联调稳定，先返回完整 JSON（含 answer 与引用来源），
 * 前端按消息气泡渲染，后续可平滑升级为 SSE。
 */
public class AiChatResponse {

    /** 问答记录 id（用于反馈与来源查询） */
    private Long chatId;

    /** 会话标识 */
    private String sessionId;

    /** 回答正文（含 [1][2] 引用角标） */
    private String answer;

    /** 引用来源列表 */
    private List<RefItem> refs;

    /** 是否命中知识库（false 表示知识库未收录） */
    private boolean hit;

    /** 回答来源模式：MODEL 大模型结合知识库 / TEMPLATE 知识库模板 / MODEL_GENERAL 模型通识 / NONE 未命中 */
    private String sourceMode;

    /** 是否为模型通识回答（未检索到资料、基于通用知识作答）；true 时 refs 必为空 */
    private boolean general;

    /** 资料域：KB 非遗知识库 / PLATFORM 平台功能资料 / GENERAL 模型通识 / CHAT 助手对话 */
    private String domain;

    public Long getChatId() {
        return chatId;
    }

    public void setChatId(Long chatId) {
        this.chatId = chatId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public List<RefItem> getRefs() {
        return refs;
    }

    public void setRefs(List<RefItem> refs) {
        this.refs = refs;
    }

    public boolean isHit() {
        return hit;
    }

    public void setHit(boolean hit) {
        this.hit = hit;
    }

    public String getSourceMode() {
        return sourceMode;
    }

    public void setSourceMode(String sourceMode) {
        this.sourceMode = sourceMode;
    }

    public boolean isGeneral() {
        return general;
    }

    public void setGeneral(boolean general) {
        this.general = general;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }
}
