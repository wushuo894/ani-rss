<template>
  <div class="poster-wrapper">
    <div ref="grid" class="poster-grid">
      <template v-if="loading">
        <div v-for="idx in 12" :key="idx" class="sk-poster-card">
          <el-skeleton-item variant="image" class="sk-poster"/>
          <el-skeleton-item variant="text" class="sk-poster-title"/>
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
            <span v-if="anime.score > 0" class="poster-score">★ {{ anime.score.toFixed(1) }}</span>
            <span v-if="anime.exists" class="poster-exists">已订阅</span>
          </span>
          <span class="poster-title" :title="anime.title">{{ anime.title }}</span>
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
  const card = grid.value.querySelector('.poster-card.is-active')
  if (!card) return
  caretLeft.value = card.offsetLeft + card.offsetWidth / 2
}

// 网格尺寸变化会改变列数，需重新定位箭头
useResizeObserver(grid, updateCaret)

watch(() => props.selected, () => {
  updateCaret()
  grid.value.querySelector('.poster-panel')?.scrollIntoView({block: 'nearest', behavior: 'smooth'})
}, {flush: 'post'})
</script>

<style scoped>
.sk-poster-card,
.poster-card {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sk-poster,
.poster-cover {
  width: 100%;
  aspect-ratio: 3 / 4;
  border-radius: 10px;
}

.sk-poster {
  height: auto;
}

.sk-poster-title {
  width: 80%;
  height: 14px;
}

.poster-wrapper {
  padding: 4px 8px 10px 4px;
}

.poster-grid {
  --poster-gap: 16px;
  --poster-max-columns: 5;
  position: relative;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(max(140px, calc((100% - (var(--poster-max-columns) - 1) * var(--poster-gap)) / var(--poster-max-columns))), 1fr));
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
  background: var(--el-fill-color-light);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.poster-cover::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  pointer-events: none;
  box-shadow: inset 0 0 0 1px var(--app-border);
}

.poster-cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.poster-card:hover .poster-cover {
  transform: translateY(-2px);
}

.poster-card:focus-visible .poster-cover,
.poster-card.is-active .poster-cover {
  box-shadow: 0 0 0 2px var(--el-bg-color-overlay), 0 0 0 4px var(--el-color-primary);
}

.poster-score,
.poster-exists {
  position: absolute;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  height: 22px;
  border-radius: 999px;
  line-height: 1;
}

.poster-score {
  top: 8px;
  right: 8px;
  gap: 3px;
  padding: 0 7px;
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #fbbf24;
  background: rgba(17, 20, 28, 0.8);
  border: 1px solid rgba(251, 191, 36, 0.35);
}

.poster-exists {
  top: 8px;
  left: 8px;
  padding: 0 8px;
  font-size: 11px;
  font-weight: 600;
  color: #34d399;
  background: rgba(6, 40, 30, 0.82);
  border: 1px solid rgba(52, 211, 153, 0.45);
}

.poster-title {
  min-height: 2.9em;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
  color: var(--el-text-color-primary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  overflow: hidden;
}

.poster-card.is-active .poster-title {
  color: var(--el-color-primary);
}

.poster-panel {
  grid-column: 1 / -1;
  position: relative;
  padding: 10px 12px;
  border-radius: var(--el-border-radius-base);
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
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
  top: -7px;
  margin-left: -7px;
  width: 12px;
  height: 12px;
  background: inherit;
  border-left: 1px solid var(--app-border);
  border-top: 1px solid var(--app-border);
  transform: rotate(45deg);
  clip-path: polygon(0 0, 100% 0, 0 100%);
}

@media (max-width: 600px) {
  .poster-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 14px 10px;
  }

  .sk-poster,
  .poster-cover {
    border-radius: 9px;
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

  .poster-title {
    font-size: 12px;
  }
}
</style>
