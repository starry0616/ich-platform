package com.yuxi.ich.ai.service;

import com.yuxi.ich.ai.entity.AiKnowledge;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AI 检索打分与多轮历史截断纯单元测试（不启动 Spring、不连数据库）。
 *
 * <p>覆盖：标题命中权重高于正文命中、打分归一化上限、历史按尾部窗口截断。
 */
@DisplayName("AI 检索打分与历史截断")
class AiRetrievalUnitTests {

    private AiKnowledge doc(String title, String content) {
        AiKnowledge k = new AiKnowledge();
        k.setTitle(title);
        k.setContent(content);
        return k;
    }

    @Test
    @DisplayName("R1. 标题命中的文档得分高于仅正文命中的文档")
    void titleHitScoresAboveContentHit() {
        AiKnowledge titleHit = doc("白族扎染技艺", "周城白族扎染以棉白布为原料。");
        AiKnowledge contentHit = doc("周城民俗概述", "白族扎染是当地代表性传统技艺。");
        List<String> keywords = List.of("扎染");

        double titleScore = AiService.scoreOf(titleHit, "扎染是什么", keywords);
        double contentScore = AiService.scoreOf(contentHit, "扎染是什么", keywords);

        assertThat(titleScore).isGreaterThan(contentScore);
        assertThat(titleScore).isGreaterThan(0);
    }

    @Test
    @DisplayName("R2. 打分归一化不超过 1.0")
    void scoreCappedAtOne() {
        AiKnowledge k = doc("白族扎染技艺", "扎染纹样扎染工序扎染染色");
        double score = AiService.scoreOf(k, "白族扎染技艺", List.of("扎染", "白族", "技艺"));
        assertThat(score).isLessThanOrEqualTo(1.0);
        assertThat(score).isGreaterThan(0);
    }

    @Test
    @DisplayName("R3. 无关键词命中时得分为 0")
    void noHitScoresZero() {
        AiKnowledge k = doc("京剧", "京剧以西皮二黄为主要声腔。");
        double score = AiService.scoreOf(k, "扎染怎么做", List.of("扎染"));
        assertThat(score).isEqualTo(0);
    }

    @Test
    @DisplayName("R4. 历史截断仅保留尾部 maxHistory 条")
    void trimHistoryKeepsTailWindow() {
        List<Map<String, String>> history = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            history.add(Map.of("role", "user", "content", "q" + i));
        }
        List<Map<String, String>> trimmed = AiService.trimHistory(history, 4);

        assertThat(trimmed).hasSize(4);
        assertThat(trimmed.get(0).get("content")).isEqualTo("q3");
        assertThat(trimmed.get(3).get("content")).isEqualTo("q6");
    }

    @Test
    @DisplayName("R5. maxHistory 为 0 或历史为空时返回空列表")
    void emptyHistoryWhenLimitZero() {
        assertThat(AiService.trimHistory(List.of(), 4)).isEmpty();
        assertThat(AiService.trimHistory(null, 4)).isEmpty();
        assertThat(AiService.trimHistory(List.of(Map.of("role", "user", "content", "q1")), 0)).isEmpty();
    }
}
