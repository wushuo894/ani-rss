<template>
  <div class="poster-wrapper">
    <div ref="grid" class="poster-grid">
      <template v-if="loading">
        <div v-for="idx in 10" :key="idx" class="sk-poster-card">
          <el-skeleton-item variant="image" class="sk-poster"/>
        </div>
      </template>
      <template v-for="anime in items" :key="anime.id">
        <button
            type="button"
            class="poster-card"
            :class="{ 'is-active': selected === anime.id }"
            :aria-expanded="selected === anime.id"
            @click="emit('toggle', anime.id)">
          <span class="poster-cover">
            <img v-if="anime.cover" :src="proxyImage(anime.cover)" :alt="anime.title" loading="lazy">
            <span v-if="anime.score > 0" class="poster-score">
              <span class="poster-score-star">★</span>
              <span>{{ anime.score.toFixed(1) }}</span>
            </span>
            <span v-if="anime.exists" class="poster-exists">已订阅</span>
            <span class="poster-overlay">
              <span class="poster-title" :title="anime.title">{{ anime.title }}</span>
            </span>
          </span>
        </button>
        <div v-if="selected === anime.id" class="poster-panel">
          <span class="poster-panel-caret" :style="{ left: `${caretLeft}px` }"/>
          <div class="poster-panel-header">
            <span class="poster-panel-title" :title="anime.title">{{ anime.title }}</span>
          </div>
          <slot :anime="anime"/>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import {ref, useTemplateRef, watch} from "vue";
import {useResizeObserver} from "@vueuse/core";
import {proxyImage} from "@/js/global.js";

const props = defineProps({
  items: {type: Array, default: () => []},
  selected: {type: String, default: ''},
  loading: Boolean
})
const emit = defineEmits(['toggle'])

const caretLeft = ref(0)
const grid = useTemplateRef('grid')

const updateCaret = () => {
  const card = grid.value?.querySelector('.poster-card.is-active')
  if (!card) return
  caretLeft.value = card.offsetLeft + card.offsetWidth / 2
}

// 网格尺寸变化会改变列数，需重新定位箭头
useResizeObserver(grid, updateCaret)

watch(() => props.selected, () => {
  updateCaret()
  grid.value?.querySelector('.poster-panel')?.scrollIntoView({block: 'nearest', behavior: 'smooth'})
}, {flush: 'post'})
</script>

<style scoped>
.sk-poster-card,
.poster-card {
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.sk-poster,
.poster-cover {
  width: 100%;
  aspect-ratio: 2 / 3;
  border-radius: 12px;
}

.sk-poster {
  height: auto;
}

.poster-wrapper {
  padding: 4px 8px 10px 4px;
}

.poster-grid {
  --poster-gap: 14px;
  --poster-max-columns: 5;
  position: relative;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(max(136px, calc((100% - (var(--poster-max-columns) - 1) * var(--poster-gap)) / var(--poster-max-columns))), 1fr));
  grid-auto-flow: row dense;
  gap: var(--poster-gap);
}

.poster-card {
  padding: 0;
  border: 0;
  background: none;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.poster-card:focus-visible {
  outline: none;
}

.poster-cover {
  position: relative;
  display: block;
  overflow: hidden;
  border: 1px solid var(--app-border, var(--el-border-color-light));
  background: var(--el-fill-color-light);
  transition: border-color 0.22s ease, box-shadow 0.24s ease, transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

/* 与订阅列表封面一致的底部暗色渐变遮罩，保证封面内白色标题清晰可读 */
.poster-cover::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  pointer-events: none;
  background: linear-gradient(
      180deg,
      rgba(0, 0, 0, 0.02) 35%,
      rgba(0, 0, 0, 0.3) 58%,
      rgba(0, 0, 0, 0.72) 78%,
      rgba(0, 0, 0, 0.92) 100%
  );
}

.poster-cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.poster-card:hover .poster-cover {
  border-color: var(--app-border-hover, var(--el-border-color));
  box-shadow: 0 12px 26px rgba(0, 0, 0, 0.26);
}

.poster-card:hover .poster-cover img {
  transform: scale(1.045);
}

.poster-card:focus-visible .poster-cover,
.poster-card.is-active .poster-cover {
  border-color: var(--el-color-primary);
  box-shadow: 0 0 0 2px var(--el-bg-color-overlay), 0 0 0 4px var(--el-color-primary);
}

.poster-score,
.poster-exists {
  position: absolute;
  z-index: 3;
  display: inline-flex;
  align-items: center;
  height: 22px;
  border-radius: 999px;
  line-height: 1;
  backdrop-filter: blur(10px) saturate(140%);
  -webkit-backdrop-filter: blur(10px) saturate(140%);
}

.poster-score {
  top: 8px;
  right: 8px;
  gap: 3px;
  padding: 0 7px;
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #fbbf24;
  background: rgba(12, 16, 24, 0.62);
  border: 1px solid rgba(255, 255, 255, 0.16);
}

.poster-score-star {
  font-size: 10px;
  line-height: 1;
}

.poster-exists {
  top: 8px;
  left: 8px;
  padding: 0 7px;
  font-size: 10px;
  font-weight: 600;
  color: #34d399;
  background: rgba(6, 40, 30, 0.72);
  border: 1px solid rgba(52, 211, 153, 0.4);
}

.poster-overlay {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 2;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: 36px 9px 10px;
  box-sizing: border-box;
  pointer-events: none;
}

.poster-title {
  width: 100%;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.35;
  color: #ffffff;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.7);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  overflow: hidden;
}

.poster-card.is-active .poster-title {
  color: color-mix(in srgb, var(--el-color-primary-light-5) 85%, #ffffff);
}

.poster-panel {
  grid-column: 1 / -1;
  position: relative;
  padding: 10px 12px;
  border-radius: var(--el-border-radius-base);
  border: 1px solid var(--app-border);
  /* 叠加弹窗不透明底色，使顶部指示三角可以干净遮盖上边框 */
  background-color: var(--el-bg-color-overlay);
  background-image: linear-gradient(var(--el-fill-color-lighter), var(--el-fill-color-lighter));
}

.poster-panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.poster-panel-title {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.poster-panel-caret {
  position: absolute;
  top: -6px;
  width: 11px;
  height: 11px;
  margin-left: -5.5px;
  background-color: var(--el-bg-color-overlay);
  background-image: linear-gradient(var(--el-fill-color-lighter), var(--el-fill-color-lighter));
  border-left: 1px solid var(--app-border);
  border-top: 1px solid var(--app-border);
  border-top-left-radius: 2px;
  transform: rotate(45deg);
  pointer-events: none;
}

@media (max-width: 600px) {
  .poster-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 12px 10px;
  }

  .sk-poster,
  .poster-cover {
    border-radius: 10px;
  }

  .poster-score,
  .poster-exists {
    height: 18px;
    padding: 0 5px;
    font-size: 10px;
  }

  .poster-score {
    top: 6px;
    right: 6px;
  }

  .poster-exists {
    top: 6px;
    left: 6px;
  }

  .poster-overlay {
    padding: 28px 7px 8px;
  }

  .poster-title {
    font-size: 12px;
  }
}
</style>
