<script setup>
// 统一非遗占位图组件（套 A「纸韵金纹」）
// 项目 / 资讯 / 活动卡片与首页 Banner 共用；名称、首字、门类标签由父级动态注入。
// 占位说明统一为「实景图片待补充」，不冒充真实新闻或活动照片。
// 比例：4:3（竖卡）、16:9（横卡/详情主图）、2.4:1（首页 Banner）；mini 用于列表内小缩略图。
import { computed } from 'vue'

const props = defineProps({
  title: { type: String, default: '' },
  category: { type: String, default: '' },
  ratio: { type: String, default: '4:3' }, // 4:3 | 16:9 | 2.4:1
  size: { type: String, default: 'normal' } // normal | mini
})

const firstChar = computed(() => {
  const t = (props.title || '').trim()
  return t ? t.charAt(0) : '非'
})

const tagText = computed(() => (props.category || '').trim())

const ratioClass = computed(() => {
  if (props.ratio === '16:9') return 'ratio-16x9'
  if (props.ratio === '2.4:1') return 'ratio-24x1'
  return 'ratio-4x3'
})

const rootClass = computed(() => [
  'ich-ph',
  ratioClass.value,
  props.size === 'mini' ? 'size-mini' : 'size-normal'
])
</script>

<template>
  <div :class="rootClass" role="img" aria-label="实景图片待补充">
    <!-- 内框金线 -->
    <div class="ph-frame"></div>
    <!-- 四角棕线 -->
    <span class="ph-corner tl"></span>
    <span class="ph-corner tr"></span>
    <span class="ph-corner bl"></span>
    <span class="ph-corner br"></span>

    <template v-if="size === 'mini'">
      <div class="ph-ring mini"><span class="ph-char">{{ firstChar }}</span></div>
    </template>

    <template v-else>
      <div class="ph-inner">
        <div class="ph-ring"><span class="ph-char">{{ firstChar }}</span></div>
        <div class="ph-text">
          <span v-if="tagText" class="ph-tag">{{ tagText }}</span>
          <div class="ph-title" :title="title">{{ title || '非遗项目' }}</div>
          <div class="ph-note">实景图片待补充</div>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.ich-ph {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, var(--ich-bg) 0%, var(--ich-gold-pale) 100%);
  font-family: 'Noto Serif SC', 'Songti SC', 'SimSun', serif;
}

.ratio-4x3 { aspect-ratio: 4 / 3; }
.ratio-16x9 { aspect-ratio: 16 / 9; }
.ratio-24x1 { aspect-ratio: 12 / 5; }

/* 内框金线 */
.ph-frame {
  position: absolute;
  inset: 12px;
  border: 1.5px solid rgba(184, 162, 122, 0.28);
  border-radius: 4px;
  pointer-events: none;
}

/* 四角棕线 */
.ph-corner {
  position: absolute;
  width: 26px;
  height: 26px;
  border-color: rgba(181, 52, 58, 0.35);
  border-style: solid;
  pointer-events: none;
}
.ph-corner.tl { top: 20px; left: 20px; border-width: 2.5px 0 0 2.5px; }
.ph-corner.tr { top: 20px; right: 20px; border-width: 2.5px 2.5px 0 0; }
.ph-corner.bl { bottom: 20px; left: 20px; border-width: 0 0 2.5px 2.5px; }
.ph-corner.br { bottom: 20px; right: 20px; border-width: 0 2.5px 2.5px 0; }

/* 圆环（渐变描边） */
.ph-ring {
  position: relative;
  flex-shrink: 0;
  width: 38%;
  max-width: 112px;
  aspect-ratio: 1;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--ich-gold-light), var(--ich-gold));
  padding: 2.5px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.ph-ring::before {
  content: '';
  position: absolute;
  width: calc(38% - 24px);
  max-width: 99px;
  aspect-ratio: 1;
  border-radius: 50%;
  border: 1px solid rgba(184, 162, 122, 0.20);
  pointer-events: none;
}
.ph-char {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  background: var(--ich-paper);
  color: var(--ich-red-dark);
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: clamp(28px, 6vw, 52px);
  line-height: 1;
}

/* 纵向布局（4:3） */
.ph-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 10px;
  padding: 16px;
  width: 100%;
}
.ratio-4x3 .ph-inner { gap: 12px; }

.ph-text {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  min-width: 0;
  width: 100%;
}

.ph-tag {
  display: inline-flex;
  align-items: center;
  padding: 3px 14px;
  border-radius: 19px;
  background: rgba(181, 52, 58, 0.06);
  border: 1px solid rgba(181, 52, 58, 0.18);
  color: var(--ich-sub);
  font-size: clamp(11px, 1.6vw, 15px);
  letter-spacing: 2px;
  max-width: 100%;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ph-title {
  color: var(--ich-ink);
  font-weight: 700;
  font-size: clamp(16px, 2.6vw, 30px);
  letter-spacing: 2px;
  max-width: 100%;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ph-note {
  color: var(--ich-muted);
  font-size: clamp(11px, 1.6vw, 15px);
  letter-spacing: 3px;
}

/* 横向布局（16:9 / 2.4:1） */
.ratio-16x9 .ph-inner,
.ratio-24x1 .ph-inner {
  flex-direction: row;
  text-align: left;
  gap: clamp(14px, 3vw, 32px);
  justify-content: flex-start;
  padding: 20px 28px;
}
.ratio-16x9 .ph-text,
.ratio-24x1 .ph-text {
  align-items: flex-start;
}
.ratio-16x9 .ph-ring,
.ratio-24x1 .ph-ring { width: 26%; max-width: 96px; }
.ratio-16x9 .ph-ring::before,
.ratio-24x1 .ph-ring::before { width: calc(26% - 22px); max-width: 85px; }
.ratio-24x1 .ph-inner { gap: clamp(18px, 3.5vw, 40px); }

/* 小缩略图：仅首字圆环 */
.size-mini .ph-ring {
  width: 100%;
  max-width: 100%;
  height: 100%;
  background: none;
  padding: 0;
}
.size-mini .ph-ring::before { display: none; }
.size-mini .ph-char {
  background: transparent;
  color: var(--ich-muted);
  font-size: clamp(18px, 3vw, 26px);
}
</style>
