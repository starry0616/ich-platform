package com.yuxi.ich.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuxi.ich.common.query.BaseQuery;
import com.yuxi.ich.common.response.PageUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.ich.ai.config.AiProperties;
import com.yuxi.ich.ai.dto.AiChatRequest;
import com.yuxi.ich.ai.dto.AiChatResponse;
import com.yuxi.ich.ai.dto.KnowledgeSaveRequest;
import com.yuxi.ich.ai.dto.RefItem;
import com.yuxi.ich.ai.entity.AiChat;
import com.yuxi.ich.ai.entity.AiKnowledge;
import com.yuxi.ich.ai.entity.AiKnowledgeChunk;
import com.yuxi.ich.ai.mapper.AiChatMapper;
import com.yuxi.ich.ai.mapper.AiKnowledgeChunkMapper;
import com.yuxi.ich.ai.mapper.AiKnowledgeMapper;
import com.yuxi.ich.common.exception.BizException;
import com.yuxi.ich.common.response.PageResult;
import com.yuxi.ich.common.response.ResultCode;
import com.yuxi.ich.common.util.ClientIpUtils;
import com.yuxi.ich.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AI 智能问答服务（说明书 4.7 / 表 6-5 接口 43—53）。
 *
 * <p>流程：问题预处理 → 关键词检索知识库 → 打分排序 → 拼装引用
 * → 生成回答（可选大模型 / 离线模板）→ 落库 → 返回。
 * 知识库未命中时不编造内容，并计入「无结果问题清单」供管理员补充。
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    /** AI 回答最大字符数（utf8mb4 TEXT 为 65535 字节，留余量取 8000 字；超长直接拒绝落库，不截断） */
    static final int MAX_ANSWER_LENGTH = 8000;

    /** 回答通道标识（落库 source_mode 与响应 sourceMode，便于排查审计） */
    static final String MODE_MODEL = "MODEL";
    static final String MODE_TEMPLATE = "TEMPLATE";
    static final String MODE_MODEL_GENERAL = "MODEL_GENERAL";
    static final String MODE_NONE = "NONE";

    /** 资料域标识（落库 answer_domain 与响应 domain）：非遗知识库 / 平台功能资料 / 模型通识 / 助手对话 */
    static final String DOMAIN_KB = "KB";
    static final String DOMAIN_PLATFORM = "PLATFORM";
    static final String DOMAIN_GENERAL = "GENERAL";
    static final String DOMAIN_CHAT = "CHAT";

    /** 通识回答前缀：明确告知为模型通用知识，非平台知识库检索结果，避免与资料来源混淆 */
    static final String GENERAL_ANSWER_PREFIX = "以下为模型通识回答，非平台知识库检索结果：\n";

    /** 平台功能资料的 source_type 取值；其余 1—4 归非遗知识库域 */
    static final int SOURCE_TYPE_PLATFORM = 5;
    private static final List<Integer> KB_SOURCE_TYPES = List.of(1, 2, 3, 4);

    /** 日常寒暄信号：问候、道别、感谢等，直接走助手对话，不依赖知识库检索 */
    private static final List<String> CHAT_GREETING_MARKERS = List.of(
            "你好", "您好", "嗨", "哈喽", "在吗", "在不在", "早上好", "下午好", "晚上好",
            "谢谢", "感谢", "辛苦了", "你好呀"
    );

    /** 助手身份信号：询问助手是谁、叫什么、自我介绍（主语为助手自身） */
    private static final List<String> CHAT_IDENTITY_MARKERS = List.of(
            "你是谁", "你叫什么", "你是什么", "你的名字", "你叫啥", "你是谁呀",
            "机器人", "智能助手", "介绍一下你自己", "介绍你自己", "你本人"
    );

    /** 助手能力信号：询问助手能做什么、能回答哪类问题（主语为助手自身，区别于平台功能介绍） */
    private static final List<String> CHAT_ABILITY_MARKERS = List.of(
            "你能做什么", "你可以做什么", "你会什么", "你会做什么", "你的能力",
            "你可以帮助我", "你能帮助我", "帮助我做什么", "你能回答", "你可以回答",
            "回答哪些", "哪些问题", "什么问题", "能干嘛", "能做哪些", "有什么能力",
            "你有什么功能", "你有哪些功能", "你能提供哪些", "你的本领"
    );

    /** 平台主体词：问句以平台 / 网站 / 系统 / 后台 / 角色为讨论对象时，优先归平台域 */
    private static final List<String> PLATFORM_SUBJECT_MARKERS = List.of(
            "平台", "网站", "系统", "本站", "本平台", "这个平台", "后台", "管理后台",
            "管理员", "普通用户", "用户角色", "角色", "权限"
    );

    /** 平台操作动词：报名 / 收藏 / 点赞等具体平台操作引导 */
    private static final List<String> PLATFORM_ACTION_MARKERS = List.of(
            "报名", "取消报名", "怎么报名", "如何报名", "收藏", "点赞", "评论", "留言",
            "怎么操作", "如何操作", "怎么用", "如何查询", "怎么查", "个人中心",
            "我的收藏", "我的发布", "我的报名", "消息", "通知", "登录", "注册", "注册账号",
            "传承人认证", "认证申请", "投稿", "发布资讯", "审核", "分类管理", "轮播",
            "操作日志", "活动列表", "项目列表", "传承人列表"
    );

    /**
     * 平台域检索专用：有区分度的操作 / 对象名词。泛词（平台、网站、系统、页面、模块、角色、权限、消息等）
     * 只用于归类，不参与 LIKE 召回，避免把无关平台文档误判为命中；此处仅放能指向具体功能或角色的实义词。
     */
    private static final List<String> PLATFORM_RETRIEVAL_MARKERS = List.of(
            "报名", "取消报名", "收藏", "点赞", "评论", "留言", "管理员", "普通用户",
            "个人中心", "我的收藏", "我的发布", "我的报名", "通知", "登录", "注册",
            "传承人认证", "认证申请", "投稿", "发布资讯", "分类管理", "轮播", "操作日志",
            "活动列表", "项目列表", "传承人列表", "审核", "功能", "栏目", "后台");

    /** 事实性 / 强实体信号：出现即按资料不足处理，不进入通识通道 */
    private static final List<String> FACTUAL_MARKERS = List.of(
            "传承人", "大师", "保护单位", "申报地区", "申报单位", "第几批", "名录",
            "政策", "条例", "办法", "展演", "展览", "认证编号", "项目编号",
            "批次", "在哪", "哪里", "哪位", "几月", "什么时候举办", "申报", "入选"
    );

    /** 通识信号：非遗概念、背景、门类、意义等基础知识类表述 */
    private static final List<String> GENERAL_MARKERS = List.of(
            "什么是非遗", "非物质文化遗产", "非遗是什么", "定义", "概念", "门类", "种类",
            "分类", "起源", "由来", "历史渊源", "文化背景", "意义", "价值", "作用",
            "为什么要保护", "怎么保护", "保护措施", "基础知识", "概述", "传统工艺",
            "传统文化表现形式", "包括哪些方面", "包括什么", "什么是传统"
    );

    /** 多轮指代代词：本轮问题含这些词且实体不全时，需结合上一轮上下文补充检索 */
    private static final List<String> PRONOUNS = List.of(
            "它", "这个", "那个", "他", "她", "上面", "刚才", "前面", "该项目", "该技艺"
    );

    /** 资料不足兜底文案（非遗事实性问题 / 模型不可用 / 离线未命中通用） */
    static final String FALLBACK_ANSWER = "很抱歉，平台非遗知识库暂未收录与该问题直接相关的可靠资料。" +
            "你可以尝试换个问法，或浏览「非遗项目」「传承人名录」栏目查找相关信息。";

    /** 平台功能问题缺少平台资料时的兜底（不凭模型臆造未实现功能） */
    static final String PLATFORM_FALLBACK_ANSWER = "关于本平台的这一问题，暂时没有整理到对应的功能说明。" +
            "你可以在前台导航栏查看「非遗项目」「传承人」「非遗资讯」「活动」「智能问答」等栏目，" +
            "或联系平台管理员确认具体功能。";

    /** 助手寒暄离线回复（模型未启用 / 调用无答案时的本地兜底） */
    static final String CHAT_GREETING_OFFLINE = "你好！我是非遗文化传承与互动平台的智能助手。" +
            "你可以向我询问非遗项目、传承人、非遗资讯与传承活动，也可以在前台浏览对应栏目。";

    /** 助手身份离线说明：基于平台定位作答，不依赖知识库命中 */
    static final String CHAT_IDENTITY_OFFLINE = "我是非遗文化传承与互动平台的智能助手，" +
            "可以帮你了解平台上的非遗项目、传承人、非遗资讯和传承活动，" +
            "并引导你进行查询、收藏、点赞、评论、活动报名和个人中心等操作。";

    /** 感谢类寒暄离线回复 */
    static final String CHAT_THANKS_OFFLINE = "不客气！如果还有其他想了解的非遗项目、传承人、资讯或活动，随时问我。";

    /** 助手能力离线说明：仅列举代码中已实现的功能，不臆造未提供的服务 */
    static final String CHAT_ABILITY_OFFLINE = "我可以为你提供这些帮助：\n" +
            "1. 介绍平台上的非遗项目、传承人名录、非遗资讯与传承活动；\n" +
            "2. 解答非遗概念、门类、技艺工序等常识；涉及名录批次、项目编号、传承人等具体事实，以平台知识库资料为准；\n" +
            "3. 引导你完成项目 / 传承人查询、收藏、点赞、评论、活动报名与个人中心操作；\n" +
            "4. 支持多轮追问，结合上下文继续回答。\n" +
            "当前模型服务暂未启用，深度问题可稍后再问，或浏览前台「非遗项目」「传承人」「非遗资讯」「活动」栏目。";

    /**
     * 问题类别：
     * <ul>
     *   <li>SMALLTALK 日常寒暄 / 身份能力；</li>
     *   <li>PLATFORM 平台功能认知与操作引导；</li>
     *   <li>KB_GENERAL 非遗通识概念；</li>
     *   <li>KB_FACTUAL 非遗专业事实（项目、传承人、名录、政策、活动等）。</li>
     * </ul>
     */
    enum Kind {
        SMALLTALK, PLATFORM, KB_GENERAL, KB_FACTUAL
    }

    /**
     * 校验模型回答长度：超过上限抛 {@link BizException}，不做静默截断，避免写入半截或超长记录。
     * 包级可见以便单元测试直接覆盖。
     */
    static void assertAnswerLength(String answer) {
        if (answer != null && answer.length() > MAX_ANSWER_LENGTH) {
            throw new BizException(ResultCode.PARAM_ERROR, "AI 回答内容过长，未能保存");
        }
    }

    private static final List<String> STOP_WORDS = List.of(
            "什么是", "什么", "怎么样", "如何", "怎样", "请问", "介绍", "一下",
            "有哪些", "有什么", "吗", "呢", "的", "了", "和", "与", "以及",
            "关于", "聊聊", "说说", "讲解", "平台", "请", "我", "你", "它",
            "哪个", "哪些", "多少", "几个", "项目", "传承人", "传承", "技艺",
            "现在", "认证", "编号", "可以", "能够");

    /** 关键词开头需剥离的引导动词 / 寒暄前缀 */
    private static final List<String> KEYWORD_PREFIX_VERBS = List.of(
            "想了解", "了解一下", "了解", "我想", "聊聊", "说说", "讲解",
            "介绍一下", "介绍", "请问", "请", "查询一下", "查一下"
    );

    /** 切分关键词时用于二次切段的噪声字符（通用疑问 / 领域泛称） */
    private static final String SPLIT_CHARS =
            "哪个哪些多少项目传承人传承技艺介绍现在几个认证编号一下吗呢啊的了是和与以及关于请我你它有特点特色哪那这";

    private final AiKnowledgeMapper knowledgeMapper;
    private final AiKnowledgeChunkMapper chunkMapper;
    private final AiChatMapper chatMapper;
    private final AiProperties properties;
    private final AiRateLimiter rateLimiter;
    private final ModelCaller modelCaller;
    private final AiModelConfigService configService;
    private final HttpServletRequest request;
    private final ClientIpUtils clientIpUtils;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiService(AiKnowledgeMapper knowledgeMapper, AiKnowledgeChunkMapper chunkMapper,
                     AiChatMapper chatMapper, AiProperties properties,
                     AiRateLimiter rateLimiter, ModelCaller modelCaller,
                     AiModelConfigService configService,
                     HttpServletRequest request,
                     ClientIpUtils clientIpUtils) {
        this.knowledgeMapper = knowledgeMapper;
        this.chunkMapper = chunkMapper;
        this.chatMapper = chatMapper;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.modelCaller = modelCaller;
        this.configService = configService;
        this.request = request;
        this.clientIpUtils = clientIpUtils;
    }

    // ==================== 前台问答（接口 43） ====================

    @Transactional(rollbackFor = Exception.class)
    public AiChatResponse chat(AiChatRequest req) {
        // 游客限流
        Long userId = SecurityUtils.getUserIdOrNull();
        if (userId == null) {
            rateLimiter.check(clientIp(), properties.getGuestLimitPerMinute());
        } else {
            rateLimiter.check("u" + userId, properties.getGuestLimitPerMinute() * 5);
        }

        long start = System.currentTimeMillis();
        String sessionId;
        List<Map<String, String>> history;
        String requestedSessionId = req.getSessionId() == null ? null : req.getSessionId().trim();
        if (requestedSessionId == null || requestedSessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString().replace("-", "");
            history = new ArrayList<>();
        } else {
            List<AiChat> existing = chatMapper.selectList(
                    Wrappers.<AiChat>lambdaQuery()
                            .select(AiChat::getId, AiChat::getUserId, AiChat::getSessionId)
                            .eq(AiChat::getSessionId, requestedSessionId));
            if (existing.isEmpty()) {
                // 不存在的 sessionId 不得直接作为已有会话继续写入，改由服务端签发新随机 UUID
                sessionId = UUID.randomUUID().toString().replace("-", "");
                history = new ArrayList<>();
            } else {
                for (AiChat item : existing) {
                    checkSessionOwner(item, userId);
                }
                sessionId = requestedSessionId;
                history = loadHistoryTurns(sessionId, userId);
            }
        }

        Kind kind = classifyKind(req.getQuestion());

        // 1. 关键词检索：文档 LIKE 召回 + 知识切片补召回；按问题类别隔离资料域
        List<String> keywords = resolveKeywords(req.getQuestion(), history);
        // 平台域：问题命中的平台实义词本身是文档原词，直接作为召回关键词，
        // 避免口语问句经虚词剥离后丢失可检索实体；仅作用于平台资料域。
        if (kind == Kind.PLATFORM) {
            String qText = req.getQuestion() == null ? "" : req.getQuestion();
            for (String marker : PLATFORM_RETRIEVAL_MARKERS) {
                if (qText.contains(marker)) {
                    addKeyword(keywords, marker);
                }
            }
        }
        Map<Long, AiKnowledge> hits = new LinkedHashMap<>();
        if (kind != Kind.SMALLTALK) {
            for (String kw : keywords) {
                List<AiKnowledge> found = knowledgeMapper.searchByKeyword(
                        kw, req.getCategoryId(), req.getRegion(), properties.getTopK() * 2);
                for (AiKnowledge k : found) {
                    if (inDomain(k, kind)) {
                        hits.putIfAbsent(k.getId(), k);
                    }
                }
                collectByChunk(kw, req.getCategoryId(), req.getRegion(), hits, kind);
                if (hits.size() >= properties.getTopK() * 3) {
                    break;
                }
            }
        }
        List<AiKnowledge> ranked = new ArrayList<>(hits.values());
        ranked.sort(Comparator.comparing(k -> -scoreOf(k, req.getQuestion(), keywords)));
        if (ranked.size() > properties.getTopK()) {
            ranked = ranked.subList(0, properties.getTopK());
        }

        // 2. 阈值判定：最高相关分低于阈值视为未命中，低相关资料不进入模型上下文
        double topScore = ranked.isEmpty() ? 0d : scoreOf(ranked.get(0), req.getQuestion(), keywords);
        boolean reliable = !ranked.isEmpty() && topScore >= properties.getMinScore();

        List<RefItem> refs = new ArrayList<>();
        String answer;
        String sourceMode;
        String domain;
        int tokenUsed = 0;
        boolean general = false;
        AiModelConfigService.Snapshot snapshot = configService.getSnapshot();

        if (kind == Kind.SMALLTALK) {
            // 日常寒暄 / 身份能力：直接走助手对话，不依赖检索；离线给本地身份 / 能力 / 寒暄模板
            domain = DOMAIN_CHAT;
            String offlineAnswer = offlineChatAnswer(req.getQuestion());
            if (snapshot.isEnabled()) {
                ModelCaller.ModelResult chatResult =
                        modelCaller.chat("", req.getQuestion(), history, ModelCaller.PromptKind.CHAT);
                if (chatResult.hasAnswer()) {
                    answer = chatResult.getAnswer();
                    tokenUsed = chatResult.getTokenUsed();
                    sourceMode = MODE_MODEL_GENERAL;
                    general = true;
                } else {
                    answer = offlineAnswer;
                    sourceMode = MODE_NONE;
                    general = true;
                }
            } else {
                answer = offlineAnswer;
                sourceMode = MODE_NONE;
                general = true;
            }
        } else if (kind == Kind.PLATFORM) {
            // 平台功能问题：优先平台功能资料；未命中不凭模型臆造未实现功能
            domain = DOMAIN_PLATFORM;
            if (reliable) {
                refs = buildRefs(ranked);
                if (snapshot.isEnabled()) {
                    String context = buildContext(ranked);
                    ModelCaller.ModelResult modelResult =
                            modelCaller.chat(context, req.getQuestion(), history, ModelCaller.PromptKind.PLATFORM);
                    if (modelResult != null && modelResult.hasAnswer()) {
                        answer = modelResult.getAnswer();
                        tokenUsed = modelResult.getTokenUsed();
                        sourceMode = MODE_MODEL;
                    } else {
                        answer = buildTemplateAnswer(ranked);
                        sourceMode = MODE_TEMPLATE;
                    }
                } else {
                    answer = buildTemplateAnswer(ranked);
                    sourceMode = MODE_TEMPLATE;
                }
            } else {
                answer = PLATFORM_FALLBACK_ANSWER;
                sourceMode = MODE_NONE;
            }
        } else {
            // 非遗通识 / 专业事实
            domain = DOMAIN_KB;
            if (reliable) {
                refs = buildRefs(ranked);
                if (snapshot.isEnabled()) {
                    String context = buildContext(ranked);
                    ModelCaller.ModelResult modelResult =
                            modelCaller.chat(context, req.getQuestion(), history, ModelCaller.PromptKind.KB);
                    if (modelResult != null && modelResult.hasAnswer()) {
                        answer = modelResult.getAnswer();
                        tokenUsed = modelResult.getTokenUsed();
                        sourceMode = MODE_MODEL;
                    } else {
                        answer = buildTemplateAnswer(ranked);
                        sourceMode = MODE_TEMPLATE;
                    }
                } else {
                    answer = buildTemplateAnswer(ranked);
                    sourceMode = MODE_TEMPLATE;
                }
            } else if (kind == Kind.KB_GENERAL && snapshot.isEnabled()) {
                // 通识未命中：模型通用知识作答，无来源卡片，明确标注
                ModelCaller.ModelResult generalResult =
                        modelCaller.chat("", req.getQuestion(), history, ModelCaller.PromptKind.GENERAL);
                if (generalResult.hasAnswer()) {
                    answer = GENERAL_ANSWER_PREFIX + generalResult.getAnswer();
                    tokenUsed = generalResult.getTokenUsed();
                    sourceMode = MODE_MODEL_GENERAL;
                    domain = DOMAIN_GENERAL;
                    general = true;
                } else {
                    answer = FALLBACK_ANSWER;
                    sourceMode = MODE_NONE;
                }
            } else {
                // 事实性问题资料不足，或离线模式：明确提示，不编造、不展示来源卡片
                answer = FALLBACK_ANSWER;
                sourceMode = MODE_NONE;
            }
        }
        log.info("AI 问答通道：question={} kind={} mode={} domain={} general={} topScore={}",
                req.getQuestion(), kind, sourceMode, domain, general, topScore);

        // 3. 落库
        AiChat record = new AiChat();
        record.setUserId(userId);
        record.setSessionId(sessionId);
        record.setQuestion(req.getQuestion());
        assertAnswerLength(answer);
        record.setAnswer(answer);
        record.setRefs(writeRefs(refs));
        record.setTopScore(BigDecimal.valueOf(topScore));
        record.setHitCount(refs.size());
        record.setTokenUsed(tokenUsed);
        record.setReviewStatus(0);
        record.setCostMs((int) (System.currentTimeMillis() - start));
        record.setSourceMode(sourceMode);
        record.setAnswerDomain(domain);
        chatMapper.insert(record);

        AiChatResponse resp = new AiChatResponse();
        resp.setChatId(record.getId());
        resp.setSessionId(sessionId);
        resp.setAnswer(answer);
        resp.setRefs(refs);
        resp.setHit(reliable);
        resp.setSourceMode(sourceMode);
        resp.setDomain(domain);
        resp.setGeneral(general);
        return resp;
    }

    /** 问答历史（登录，接口 44） */
    public PageResult<AiChat> history(long pageNum, long pageSize) {
        Long userId = SecurityUtils.getUserId();
        long safeNum = BaseQuery.normalizePageNum(pageNum);
        long safeSize = BaseQuery.normalizePageSize(pageSize);
        Page<AiChat> page = chatMapper.selectPage(
                new Page<>(safeNum, safeSize),
                Wrappers.<AiChat>lambdaQuery()
                        .eq(AiChat::getUserId, userId)
                        .orderByDesc(AiChat::getCreateTime)
                        .orderByDesc(AiChat::getId));
        return PageUtil.of(page);
    }

    /** AI 服务状态（公开）：不回显密钥、接口地址等敏感配置 */
    public Map<String, Object> aiStatus() {
        AiModelConfigService.Snapshot snapshot = configService.getSnapshot();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("modelEnabled", snapshot.isEnabled());
        status.put("topK", properties.getTopK());
        status.put("offlineHint", snapshot.isEnabled()
                ? "当前由大模型结合知识库资料生成回答"
                : "当前为知识库离线模式，回答基于已审核资料模板整理");
        return status;
    }

    /** 引用来源（接口 46，公开；登录/游客均需通过会话归属校验） */
    public List<RefItem> refs(Long chatId, String sessionId) {
        AiChat chat = chatMapper.selectById(chatId);
        if (chat == null) {
            throw new BizException(ResultCode.NOT_FOUND, "问答记录不存在");
        }
        // 先完成归属校验，再读取引用内容，避免仅凭 chatId 读取他人会话
        checkChatReadable(chat, sessionId);
        return readRefs(chat.getRefs());
    }

    /** 用户反馈（接口 45） */
    @Transactional(rollbackFor = Exception.class)
    public void feedback(Long chatId, String sessionId, Boolean useful) {
        if (useful == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "缺少反馈值");
        }
        AiChat exist = chatMapper.selectById(chatId);
        if (exist == null) {
            throw new BizException(ResultCode.NOT_FOUND, "问答记录不存在");
        }
        checkChatReadable(exist, sessionId);
        AiChat update = new AiChat();
        update.setId(chatId);
        update.setIsUseful(useful ? 1 : 0);
        chatMapper.updateById(update);
    }

    /**
     * 会话归属校验（refs 与 feedback 共用，保证两处口径一致）。
     *
     * <p>登录用户：会话 userId 必须等于当前用户；管理员不设例外——
     * 管理端复核走后端 chatLogs 审计接口，不通过前台 refs 越权读取。
     * 游客会话 userId 为空，只能凭创建会话时返回的 sessionId 读取自己的会话，
     * 不能读取其他游客或登录用户的会话。
     */
    private void checkChatReadable(AiChat chat, String sessionId) {
        Long userId = SecurityUtils.getUserIdOrNull();
        if (userId != null) {
            if (chat.getUserId() == null || !userId.equals(chat.getUserId())) {
                throw new BizException(ResultCode.FORBIDDEN, "无权访问该问答记录");
            }
            return;
        }
        if (chat.getUserId() != null
                || sessionId == null || sessionId.isBlank()
                || !sessionId.equals(chat.getSessionId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权访问该问答记录");
        }
    }

    /**
     * 续聊会话归属校验（与 checkChatReadable 保持一致）：
     * 登录用户只能继续自己 userId 对应的会话，不能继续他人或游客会话；
     * 游客只能继续 userId 为空的游客会话，不能继续任何登录用户的会话。
     */
    private void checkSessionOwner(AiChat chat, Long currentUserId) {
        if (currentUserId != null) {
            if (chat.getUserId() == null || !currentUserId.equals(chat.getUserId())) {
                throw new BizException(ResultCode.FORBIDDEN, "无权访问该问答会话");
            }
            return;
        }
        if (chat.getUserId() != null) {
            throw new BizException(ResultCode.FORBIDDEN, "无权访问该问答会话");
        }
    }


    // ==================== 管理端：知识库（接口 47—52） ====================

    /** 知识文档分页 */
    public PageResult<AiKnowledge> pageKnowledge(String keyword, Integer sourceType,
                                                 long pageNum, long pageSize) {
        long safeNum = BaseQuery.normalizePageNum(pageNum);
        long safeSize = BaseQuery.normalizePageSize(pageSize);
        var query = Wrappers.<AiKnowledge>lambdaQuery()
                .like(keyword != null && !keyword.isBlank(),
                        AiKnowledge::getTitle, keyword)
                .eq(sourceType != null, AiKnowledge::getSourceType, sourceType)
                .orderByDesc(AiKnowledge::getCreateTime)
                .orderByDesc(AiKnowledge::getId);
        Page<AiKnowledge> page = knowledgeMapper.selectPage(new Page<>(safeNum, safeSize), query);
        return PageUtil.of(page);
    }

    /** 新增知识文档（自动分块并置为已索引） */
    @Transactional(rollbackFor = Exception.class)
    public Long createKnowledge(KnowledgeSaveRequest req) {
        AiKnowledge doc = new AiKnowledge();
        doc.setTitle(req.getTitle());
        doc.setSourceType(req.getSourceType());
        doc.setSourceId(req.getSourceId());
        doc.setCategoryId(req.getCategoryId());
        doc.setRegion(req.getRegion());
        doc.setContent(req.getContent());
        doc.setIndexStatus(1);
        knowledgeMapper.insert(doc);
        reindexChunks(doc.getId());
        return doc.getId();
    }

    /** 更新知识文档（内容变更后重新分块） */
    @Transactional(rollbackFor = Exception.class)
    public void updateKnowledge(Long id, KnowledgeSaveRequest req) {
        AiKnowledge exist = knowledgeMapper.selectById(id);
        if (exist == null) {
            throw new BizException(ResultCode.NOT_FOUND, "知识文档不存在");
        }
        AiKnowledge doc = new AiKnowledge();
        doc.setId(id);
        doc.setTitle(req.getTitle());
        doc.setSourceType(req.getSourceType());
        doc.setSourceId(req.getSourceId());
        doc.setCategoryId(req.getCategoryId());
        doc.setRegion(req.getRegion());
        doc.setContent(req.getContent());
        knowledgeMapper.updateById(doc);
        reindexChunks(id);
    }

    /** 删除知识文档（逻辑删除 + 物理删切片） */
    @Transactional(rollbackFor = Exception.class)
    public void deleteKnowledge(Long id) {
        AiKnowledge exist = knowledgeMapper.selectById(id);
        if (exist == null) {
            throw new BizException(ResultCode.NOT_FOUND, "知识文档不存在");
        }
        knowledgeMapper.deleteById(id);
        chunkMapper.delete(Wrappers.<AiKnowledgeChunk>lambdaQuery()
                .eq(AiKnowledgeChunk::getKnowledgeId, id));
    }

    /** 全量重建索引（接口 52：重新分块全部已审核文档） */
    @Transactional(rollbackFor = Exception.class)
    public int reindexAll() {
        List<AiKnowledge> docs = knowledgeMapper.selectList(
                Wrappers.<AiKnowledge>lambdaQuery().eq(AiKnowledge::getIndexStatus, 1));
        for (AiKnowledge doc : docs) {
            reindexChunks(doc.getId());
        }
        log.info("AI 知识库全量重建完成，处理 {} 篇文档", docs.size());
        return docs.size();
    }

    // ==================== 管理端：问答日志（接口 53） ====================

    /** 问答日志分页 */
    public PageResult<AiChat> chatLogs(String keyword, Integer reviewStatus,
                                       long pageNum, long pageSize) {
        long safeNum = BaseQuery.normalizePageNum(pageNum);
        long safeSize = BaseQuery.normalizePageSize(pageSize);
        var query = Wrappers.<AiChat>lambdaQuery()
                .like(keyword != null && !keyword.isBlank(), AiChat::getQuestion, keyword)
                .eq(reviewStatus != null, AiChat::getReviewStatus, reviewStatus)
                .orderByDesc(AiChat::getCreateTime)
                .orderByDesc(AiChat::getId);
        Page<AiChat> page = chatMapper.selectPage(new Page<>(safeNum, safeSize), query);
        return PageUtil.of(page);
    }

    /** 复核问答记录 */
    @Transactional(rollbackFor = Exception.class)
    public void reviewChat(Long id, Integer reviewStatus) {
        if (reviewStatus == null || (reviewStatus != 1 && reviewStatus != 2)) {
            throw new BizException(ResultCode.PARAM_ERROR, "复核状态不合法");
        }
        AiChat exist = chatMapper.selectById(id);
        if (exist == null) {
            throw new BizException(ResultCode.NOT_FOUND, "问答记录不存在");
        }
        AiChat update = new AiChat();
        update.setId(id);
        update.setReviewStatus(reviewStatus);
        chatMapper.updateById(update);
    }

    /** 无结果问题清单（供管理员补知识库） */
    public List<Map<String, Object>> unresolvedQuestions(int limit) {
        int safeLimit = BaseQuery.normalizeLimit(limit, 20, BaseQuery.MAX_PAGE_SIZE);
        return chatMapper.selectUnresolved(properties.getMinScore(), safeLimit);
    }

    // ==================== 内部方法 ====================

    /**
     * 简单关键词切分。
     *
     * <p>步骤：按标点 / 空格切分 → 过滤停用词 → 追加「剥离尾部虚词」候选。
     * 例：「玉溪青花瓷是什么」经停用词过滤后为「玉溪青花瓷是」，
     * 与文档标题「玉溪青花瓷烧制技艺」无法 LIKE 连续匹配，故再剥离尾部
     * 「是/的/了/吗/呢/啊」生成「玉溪青花瓷」，保证召回。
     */
    private List<String> splitKeywords(String question) {
        String text = question == null ? "" : question.replaceAll("[，。！？、；：,.!?;:\\s]+", " ");
        List<String> result = new ArrayList<>();
        for (String token : text.split(" ")) {
            if (token == null || token.isBlank() || token.length() < 2) {
                continue;
            }
            String cleaned = token;
            // 先循环剥离开头的寒暄 / 引导动词（如“我想了解 / 介绍一下”），
            // 必须在单字虚词清理之前完成，否则“了 / 的”等会先破坏前缀词导致剥离失效；
            // 循环剥离以覆盖“我想”+“了解”这类多层前缀叠加。
            boolean prefixChanged = true;
            while (prefixChanged) {
                prefixChanged = false;
                for (String prefix : KEYWORD_PREFIX_VERBS) {
                    if (!cleaned.isBlank() && cleaned.startsWith(prefix)) {
                        cleaned = cleaned.substring(prefix.length());
                        prefixChanged = true;
                        break;
                    }
                }
            }
            for (String stop : STOP_WORDS) {
                cleaned = cleaned.replace(stop, "");
            }
            if (cleaned.isBlank()) {
                continue;
            }
            if (cleaned.length() > 30) {
                cleaned = cleaned.substring(0, 30);
            }
            addKeyword(result, cleaned);
            // 按噪声词二次切段，提取句首实体（如姓名、项目名）提升 LIKE 召回
            for (String part : cleaned.split("[" + SPLIT_CHARS + "]")) {
                if (part != null && part.length() >= 2) {
                    addKeyword(result, part.length() > 30 ? part.substring(0, 30) : part);
                }
            }
            // 候选：剥离尾部虚词后更利于 LIKE 命中
            String trimmed = cleaned;
            while (trimmed.length() > 2
                    && "是的了吗呢啊".indexOf(trimmed.charAt(trimmed.length() - 1)) >= 0) {
                trimmed = trimmed.substring(0, trimmed.length() - 1);
            }
            if (trimmed.length() >= 2 && !trimmed.equals(cleaned)) {
                addKeyword(result, trimmed);
            }
        }
        if (result.isEmpty()) {
            addKeyword(result, text.length() > 30 ? text.substring(0, 30) : text);
        }
        return result;
    }

    private void addKeyword(List<String> list, String keyword) {
        if (!list.contains(keyword)) {
            list.add(keyword);
        }
    }

    /**
     * 检索打分（包级可见以便单测）。
     *
     * <p>统计关键词在标题 / 正文中的命中次数：标题命中权重 ×3，正文命中 ×1；
     * 标题与问题互相包含给予额外加分；归一化到 0–1。
     */
    static double scoreOf(AiKnowledge k, String question, List<String> keywords) {
        if (k == null) {
            return 0d;
        }
        String title = k.getTitle() == null ? "" : k.getTitle();
        String content = k.getContent() == null ? "" : k.getContent();
        double score = 0d;
        if (keywords != null) {
            for (String kw : keywords) {
                if (kw == null || kw.isBlank()) {
                    continue;
                }
                if (title.contains(kw)) {
                    score += 3;
                }
                if (content.contains(kw)) {
                    score += 1;
                }
            }
        }
        String q = question == null ? "" : question;
        if (!q.isBlank()) {
            if (title.contains(q)) {
                score += 2;
            } else if (title.length() >= 2 && q.contains(title)) {
                score += 1.5;
            }
        }
        return Math.min(1.0, score / 6.0);
    }

    /** 罗马数字项目编号字符（如 Ⅷ-98），出现即视为具体事实性问题 */
    private static final String ROMAN_NUMERALS = "ⅠⅡⅢⅣⅤⅥⅦⅧⅨⅩ";

    /**
     * 问题分类（包级可见以便单测）。
     *
     * <p>判定顺序：日常寒暄身份 → 平台功能 / 操作引导 → 事实性强信号（编号、传承人、名录、政策等）
     * → 非遗通识概念；都不命中时保守归为非遗事实性，避免把无法核实的问题交给模型自由发挥。
     */
    static Kind classifyKind(String question) {
        String q = question == null ? "" : question;
        // 1. 平台主体或平台操作优先：避免“这个平台有什么功能”被助手能力问句截胡
        if (containsAny(q, PLATFORM_SUBJECT_MARKERS) || containsAny(q, PLATFORM_ACTION_MARKERS)) {
            return Kind.PLATFORM;
        }
        // 2. 寒暄 / 助手身份 / 助手能力：走助手对话，不依赖知识库检索
        if (containsAny(q, CHAT_GREETING_MARKERS) || containsAny(q, CHAT_IDENTITY_MARKERS)
                || containsAny(q, CHAT_ABILITY_MARKERS)) {
            return Kind.SMALLTALK;
        }
        if (hasRomanNumeral(q) || q.matches(".*\\d{2}-\\d{3,4}.*")) {
            return Kind.KB_FACTUAL;
        }
        for (String marker : FACTUAL_MARKERS) {
            if (q.contains(marker)) {
                return Kind.KB_FACTUAL;
            }
        }
        for (String marker : GENERAL_MARKERS) {
            if (q.contains(marker)) {
                return Kind.KB_GENERAL;
            }
        }
        return Kind.KB_FACTUAL;
    }

    /** 问句是否命中任一标记子串。 */
    private static boolean containsAny(String q, List<String> markers) {
        for (String marker : markers) {
            if (q.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    /** 离线助手对话模板选择：身份 > 能力 > 寒暄，基于平台已实现功能作答，不返回知识库未收录。 */
    private String offlineChatAnswer(String question) {
        String q = question == null ? "" : question;
        if (containsAny(q, CHAT_IDENTITY_MARKERS)) {
            return CHAT_IDENTITY_OFFLINE;
        }
        if (containsAny(q, CHAT_ABILITY_MARKERS)) {
            return CHAT_ABILITY_OFFLINE;
        }
        if (q.contains("谢谢") || q.contains("感谢") || q.contains("辛苦了")) {
            return CHAT_THANKS_OFFLINE;
        }
        return CHAT_GREETING_OFFLINE;
    }

    private static boolean hasRomanNumeral(String q) {
        for (char c : q.toCharArray()) {
            if (ROMAN_NUMERALS.indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** 知识切片通道补召回：按切片正文命中收集所属文档，并入候选集；按问题类别隔离资料域。 */
    private void collectByChunk(String keyword, Long categoryId, String region,
                                Map<Long, AiKnowledge> hits, Kind kind) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        List<AiKnowledgeChunk> chunks = chunkMapper.selectList(
                Wrappers.<AiKnowledgeChunk>lambdaQuery()
                        .like(AiKnowledgeChunk::getContent, keyword));
        if (chunks.isEmpty()) {
            return;
        }
        List<Long> knowledgeIds = chunks.stream()
                .map(AiKnowledgeChunk::getKnowledgeId)
                .distinct()
                .toList();
        List<AiKnowledge> docs = knowledgeMapper.selectList(
                Wrappers.<AiKnowledge>lambdaQuery()
                        .in(AiKnowledge::getId, knowledgeIds)
                        .eq(AiKnowledge::getIndexStatus, 1)
                        .eq(categoryId != null, AiKnowledge::getCategoryId, categoryId)
                        .like(region != null && !region.isBlank(),
                                AiKnowledge::getRegion, region));
        for (AiKnowledge k : docs) {
            if (inDomain(k, kind)) {
                hits.putIfAbsent(k.getId(), k);
            }
        }
    }

    /** 判断文档是否属于当前问题类别对应的资料域。 */
    private boolean inDomain(AiKnowledge k, Kind kind) {
        if (k == null || k.getSourceType() == null) {
            return false;
        }
        if (kind == Kind.PLATFORM) {
            return k.getSourceType() == SOURCE_TYPE_PLATFORM;
        }
        return KB_SOURCE_TYPES.contains(k.getSourceType());
    }

    /** 由召回文档组装引用来源列表。 */
    private List<RefItem> buildRefs(List<AiKnowledge> ranked) {
        List<RefItem> refs = new ArrayList<>();
        for (AiKnowledge k : ranked) {
            refs.add(new RefItem(k.getTitle(), k.getSourceType(), k.getSourceId(),
                    frontUrlOf(k.getSourceType(), k.getSourceId()),
                    snippetOf(k.getContent())));
        }
        return refs;
    }

    /**
     * 解析检索关键词：本轮问题切词；若本轮为指代追问（含代词且实体关键词少），
     * 合并上一轮用户问题补充检索，缓解“它 / 这个项目”等上下文指代丢失。
     */
    private List<String> resolveKeywords(String question, List<Map<String, String>> history) {
        List<String> keywords = splitKeywords(question);
        boolean pronominal = PRONOUNS.stream().anyMatch(p -> question != null && question.contains(p));
        if (pronominal && keywords.size() < 2 && history != null) {
            for (int i = history.size() - 1; i >= 0; i--) {
                Map<String, String> turn = history.get(i);
                if ("user".equals(turn.get("role")) && turn.get("content") != null) {
                    for (String kw : splitKeywords(turn.get("content"))) {
                        addKeyword(keywords, kw);
                    }
                    break;
                }
            }
        }
        return keywords;
    }

    /**
     * 取当前会话最近 N 轮历史，组装为交替消息（user / assistant）。
     * 必须同时按 sessionId 与身份（登录 userId / 游客 IS NULL）隔离查询，防止跨用户上下文泄露。
     * 包级可见以便单测覆盖截断与隔离逻辑。
     */
    List<Map<String, String>> loadHistoryTurns(String sessionId, Long userId) {
        List<Map<String, String>> turns = new ArrayList<>();
        if (sessionId == null || sessionId.isBlank()) {
            return turns;
        }
        int maxHistory = configService.getSnapshot().getMaxHistory();
        int limit = Math.min(Math.max(0, maxHistory), 20);
        if (limit == 0) {
            return turns;
        }
        var query = Wrappers.<AiChat>lambdaQuery()
                .eq(AiChat::getSessionId, sessionId);
        if (userId != null) {
            query.eq(AiChat::getUserId, userId);
        } else {
            query.isNull(AiChat::getUserId);
        }
        query.orderByDesc(AiChat::getCreateTime).orderByDesc(AiChat::getId);
        Page<AiChat> page = chatMapper.selectPage(new Page<>(1, limit, false), query);
        List<AiChat> recent = new ArrayList<>(page.getRecords());
        // 取到的是倒序，反转回正序后成对加入
        java.util.Collections.reverse(recent);
        for (AiChat chat : recent) {
            if (chat.getQuestion() != null && !chat.getQuestion().isBlank()) {
                turns.add(Map.of("role", "user", "content", chat.getQuestion()));
            }
            if (chat.getAnswer() != null && !chat.getAnswer().isBlank()) {
                turns.add(Map.of("role", "assistant", "content", chat.getAnswer()));
            }
        }
        return trimHistory(turns, limit);
    }

    /** 历史消息截断：仅保留尾部 maxHistory 条（包级可见以便单测）。 */
    static List<Map<String, String>> trimHistory(List<Map<String, String>> history, int maxHistory) {
        if (history == null || history.isEmpty() || maxHistory <= 0) {
            return new ArrayList<>();
        }
        int size = history.size();
        return new ArrayList<>(history.subList(Math.max(0, size - maxHistory), size));
    }

    /** 离线模板回答（含 [n] 引用角标，注明来源范围） */
    private String buildTemplateAnswer(List<AiKnowledge> ranked) {
        StringBuilder sb = new StringBuilder();
        sb.append("根据平台非遗知识库的已审核资料，为你整理如下：\n\n");
        for (int i = 0; i < ranked.size(); i++) {
            AiKnowledge k = ranked.get(i);
            sb.append("[").append(i + 1).append("] ")
                    .append(k.getTitle()).append("\n")
                    .append(snippetOf(k.getContent())).append("\n\n");
        }
        sb.append("（以上内容来自平台非遗知识库，引用来源见下方卡片；")
                .append("知识库未覆盖的细节建议咨询当地文化和旅游部门。）");
        return sb.toString();
    }

    /** 拼装给大模型的上下文 */
    private String buildContext(List<AiKnowledge> ranked) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ranked.size(); i++) {
            AiKnowledge k = ranked.get(i);
            sb.append("[").append(i + 1).append("] ").append(k.getTitle()).append("\n")
                    .append(k.getContent()).append("\n\n");
        }
        return sb.toString();
    }

    /** 内容摘要（200 字内） */
    private String snippetOf(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String flat = content.replaceAll("\\s+", " ");
        return flat.length() <= 200 ? flat : flat.substring(0, 200) + "…";
    }

    /** 前端跳转路由 */
    private String frontUrlOf(Integer sourceType, Long sourceId) {
        if (sourceId == null) {
            return null;
        }
        return switch (sourceType) {
            case 1 -> "/project/" + sourceId;
            case 2 -> "/inheritor/" + sourceId;
            case 3 -> "/article/" + sourceId;
            default -> null;
        };
    }

    /** 重新分块：按 500 字切分（重叠 50 字），并回填 chunk_count */
    private void reindexChunks(Long knowledgeId) {
        AiKnowledge doc = knowledgeMapper.selectById(knowledgeId);
        if (doc == null) {
            return;
        }
        chunkMapper.delete(Wrappers.<AiKnowledgeChunk>lambdaQuery()
                .eq(AiKnowledgeChunk::getKnowledgeId, knowledgeId));
        String content = doc.getContent();
        if (content == null || content.isBlank()) {
            updateChunkCount(knowledgeId, 0);
            return;
        }
        int chunkSize = 500;
        int overlap = 50;
        List<AiKnowledgeChunk> chunks = new ArrayList<>();
        int index = 0;
        int pos = 0;
        while (pos < content.length()) {
            int end = Math.min(pos + chunkSize, content.length());
            AiKnowledgeChunk chunk = new AiKnowledgeChunk();
            chunk.setKnowledgeId(knowledgeId);
            chunk.setChunkIndex(index++);
            chunk.setContent(content.substring(pos, end));
            chunks.add(chunk);
            if (end >= content.length()) {
                break;
            }
            pos = end - overlap;
        }
        if (chunks.isEmpty()) {
            updateChunkCount(knowledgeId, 0);
            return;
        }
        for (AiKnowledgeChunk c : chunks) {
            chunkMapper.insert(c);
        }
        updateChunkCount(knowledgeId, chunks.size());
    }

    private void updateChunkCount(Long knowledgeId, int count) {
        AiKnowledge update = new AiKnowledge();
        update.setId(knowledgeId);
        update.setChunkCount(count);
        update.setIndexStatus(1);
        knowledgeMapper.updateById(update);
    }

    private String writeRefs(List<RefItem> refs) {
        try {
            return objectMapper.writeValueAsString(refs);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<RefItem> readRefs(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<RefItem>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** 客户端 IP：与 AuthService 共用可信代理校验，默认只认 remoteAddr */
    private String clientIp() {
        return clientIpUtils.resolve(request);
    }
}
