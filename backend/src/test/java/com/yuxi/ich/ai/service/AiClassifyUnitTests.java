package com.yuxi.ich.ai.service;

import com.yuxi.ich.ai.service.AiService.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 问题分类纯单元测试（不启动 Spring、不连数据库）。
 *
 * <p>覆盖五类：日常寒暄 SMALLTALK、平台功能 PLATFORM、非遗通识 KB_GENERAL、
 * 非遗事实 KB_FACTUAL；无法判定时保守归为 KB_FACTUAL。
 */
@DisplayName("AI 问答：五类问题分类")
class AiClassifyUnitTests {

    @Test
    @DisplayName("C1. 寒暄、身份、能力介绍归入 SMALLTALK")
    void smallTalkQuestionsClassifiedAsSmallTalk() {
        assertThat(AiService.classifyKind("你好")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你是谁")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你能做什么")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("谢谢")).isEqualTo(Kind.SMALLTALK);
    }

    @Test
    @DisplayName("C2. 平台功能与操作引导归入 PLATFORM")
    void platformQuestionsClassifiedAsPlatform() {
        assertThat(AiService.classifyKind("这个平台有什么功能")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("普通用户可以使用哪些功能")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("管理员可以做什么")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("如何报名活动")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("怎么收藏一个项目")).isEqualTo(Kind.PLATFORM);
    }

    @Test
    @DisplayName("C3. 概念、定义、门类、意义等通识归入 KB_GENERAL")
    void generalQuestionsClassifiedAsGeneral() {
        assertThat(AiService.classifyKind("非物质文化遗产是什么")).isEqualTo(Kind.KB_GENERAL);
        assertThat(AiService.classifyKind("非遗的定义是什么")).isEqualTo(Kind.KB_GENERAL);
        assertThat(AiService.classifyKind("非遗有哪些门类")).isEqualTo(Kind.KB_GENERAL);
        assertThat(AiService.classifyKind("为什么要保护非物质文化遗产")).isEqualTo(Kind.KB_GENERAL);
        assertThat(AiService.classifyKind("传统工艺一般是怎么传承下去的")).isEqualTo(Kind.KB_GENERAL);
    }

    @Test
    @DisplayName("C4. 项目、传承人、名录批次、编号等事实归入 KB_FACTUAL")
    void factualQuestionsClassifiedAsFactual() {
        assertThat(AiService.classifyKind("白族扎染技艺的传承人是谁")).isEqualTo(Kind.KB_FACTUAL);
        assertThat(AiService.classifyKind("建水紫陶列入第几批名录")).isEqualTo(Kind.KB_FACTUAL);
        assertThat(AiService.classifyKind("段银开的认证编号是多少")).isEqualTo(Kind.KB_FACTUAL);
        assertThat(AiService.classifyKind("Ⅷ-98 是什么项目")).isEqualTo(Kind.KB_FACTUAL);
        assertThat(AiService.classifyKind("云南有哪些非遗项目")).isEqualTo(Kind.KB_FACTUAL);
        assertThat(AiService.classifyKind("下个月有什么非遗展演活动")).isEqualTo(Kind.KB_FACTUAL);
    }

    @Test
    @DisplayName("C5. 无法判定的模糊问题保守归为 KB_FACTUAL")
    void ambiguousQuestionDefaultsToFactual() {
        assertThat(AiService.classifyKind("")).isEqualTo(Kind.KB_FACTUAL);
        assertThat(AiService.classifyKind("嗯")).isEqualTo(Kind.KB_FACTUAL);
    }

    @Test
    @DisplayName("C6. 身份 / 能力口语变体归入 SMALLTALK，不再误判进知识库")
    void identityAndAbilityVariantsClassifiedAsSmallTalk() {
        assertThat(AiService.classifyKind("你叫什么名字")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你是谁呀")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你可以帮助我做什么")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你可以帮助我什么")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你能回答哪些类型的问题")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你有什么功能")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("你有哪些功能")).isEqualTo(Kind.SMALLTALK);
        assertThat(AiService.classifyKind("谢谢你的帮助")).isEqualTo(Kind.SMALLTALK);
    }

    @Test
    @DisplayName("C7. 平台主体 / 操作问题归入 PLATFORM，与助手能力问句区分")
    void platformSubjectAndActionClassifiedAsPlatform() {
        assertThat(AiService.classifyKind("这个平台主要有哪些功能")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("如何查询非遗项目")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("如何收藏项目")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("如何报名活动")).isEqualTo(Kind.PLATFORM);
        assertThat(AiService.classifyKind("普通用户可以使用哪些功能")).isEqualTo(Kind.PLATFORM);
    }
}
