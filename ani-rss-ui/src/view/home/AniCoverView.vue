<template>
  <div class="cover-card">
    <div class="cover-image-container"
         :class="{'is-disabled': !item.enable}"
         @click="handleCoverClick">
      <img v-if="item.cover"
           :src="toApiFile(item.cover)"
           :alt="item.title"
           class="cover-image">
      <div v-else class="cover-image cover-empty">
        <el-icon>
          <Picture/>
        </el-icon>
      </div>
      <button v-if="scoreText" class="cover-score" type="button" @click.stop="emit('rate', item)">
        <span class="cover-score-star">★</span>
        <span>{{ scoreText }}</span>
      </button>
      <div v-if="!item.enable || hasStandbyRss" class="cover-top-badges">
        <span v-if="!item.enable" class="cover-badge is-disabled">未启用</span>
        <span v-if="hasStandbyRss" class="cover-badge is-standby">备用RSS</span>
      </div>
      <div class="cover-overlay">
        <el-text class="cover-title" line-clamp="2" @click.stop="openBgmUrl(item)">
          {{ item.title }}
        </el-text>
        <div class="cover-meta">
          <div class="cover-meta-line">
            <span class="cover-meta-fixed">{{ seasonText }}</span>
            <span class="cover-subgroup">{{ subgroupText }}</span>
          </div>
        </div>
      </div>
      <div v-if="episodePercent !== null" class="cover-progress" aria-hidden="true">
        <span class="cover-progress-fill" :style="{ width: `${episodePercent}%` }"/>
      </div>
      <div class="cover-actions" :class="{'is-open': actionsVisible}">
        <el-dropdown trigger="click"
                     placement="top-end"
                     @visible-change="actionsVisible = $event">
          <el-button class="cover-action-button" bg circle text @click.stop>
            <el-icon>
              <Fold/>
            </el-icon>
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="emit('playlist', item)">
                <el-text>
                  <el-icon>
                    <Files/>
                  </el-icon>
                  列表
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item @click="emit('cover', item)">
                <el-text>
                  <el-icon>
                    <Picture/>
                  </el-icon>
                  封面
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item v-if="showScore" @click="emit('rate', item)">
                <el-text>
                  <el-icon>
                    <Star/>
                  </el-icon>
                  评分
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item :disabled="rssStatus.running" @click="refreshAni" divided>
                <el-text>
                  <el-icon>
                    <RefreshRight/>
                  </el-icon>
                  {{ rssStatus.running ? '刷新中…' : '刷新' }}
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item @click="scrape(false)">
                <el-text>
                  <el-icon>
                    <RefreshRight/>
                  </el-icon>
                  刮削
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item @click="scrape(true)">
                <el-text type="warning">
                  <el-icon>
                    <Refresh/>
                  </el-icon>
                  刮削 [F]
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item @click="emit('edit', item)" divided>
                <el-text type="primary">
                  <el-icon>
                    <EditIcon/>
                  </el-icon>
                  编辑
                </el-text>
              </el-dropdown-item>
              <el-dropdown-item @click="emit('del', [item])">
                <el-text type="danger">
                  <el-icon>
                    <Delete/>
                  </el-icon>
                  删除
                </el-text>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>
    <div class="cover-below-meta">
      <div class="cover-below-left">
        <span class="cover-type-pill" :class="{ 'is-ova': item.ova }">
          {{ item.ova ? 'OVA' : 'TV' }}
        </span>
        <span class="cover-episode-text">{{ episodeText }}</span>
      </div>
      <span v-if="showLastDownloadTime" class="cover-update-text" :title="updateText">
        {{ updateText }}
      </span>
    </div>
  </div>
</template>

<script setup>
import {computed, ref} from "vue";
import {Delete, Edit as EditIcon, Files, Fold, Picture, Refresh, RefreshRight, Star} from "@element-plus/icons-vue";
import {ElMessage, ElText} from "element-plus";
import {coverClickAction, showLastDownloadTime, showScore, toApiFile} from "@/js/global.js";
import {fromNow} from "@/js/format.js";
import * as http from "@/js/http.js";
import {notifyRssRefreshStarted, rssStatus} from "@/js/rss-status.js";

const actionsVisible = ref(false)
const props = defineProps(["item"])

const hasStandbyRss = computed(() => (props.item.standbyRssList || []).length > 0)
const subgroupText = computed(() => props.item.subgroup || '未知字幕组')
// 封面底部主信息展示当前订阅的季数。
const seasonText = computed(() => `第 ${props.item.season || 1} 季`)
const scoreText = computed(() => {
  if (!showScore.value) {
    return ''
  }
  const score = Number(props.item.score)
  return Number.isFinite(score) && score > 0 ? score.toFixed(1) : ''
})
const episodeText = computed(() => {
  const current = props.item.currentEpisodeNumber || 0
  const total = props.item.totalEpisodeNumber || '*'
  return `${current}/${total}`
})

const episodePercent = computed(() => {
  const total = Number(props.item.totalEpisodeNumber)
  if (!Number.isFinite(total) || total <= 0) {
    return null
  }
  const current = Number(props.item.currentEpisodeNumber) || 0
  return Math.max(0, Math.min(100, Math.round((current / total) * 100)))
})

const updateText = computed(() => {
  let {lastDownloadTime, releaseDate} = props.item;
  if (lastDownloadTime > 0) {
    return fromNow(lastDownloadTime)
  }
  if (releaseDate) {
    return fromNow(releaseDate)
  }
  return '未更新'
})

// 从封面菜单直接刷新当前订阅。
const refreshAni = () => {
  if (rssStatus.value.running) {
    return
  }
  http.refreshAni(props.item)
      .then(res => {
        ElMessage.success(res.message)
        notifyRssRefreshStarted()
      })
}

// 从封面菜单发起普通或强制刮削。
const scrape = force => {
  http.scrape(force, props.item)
      .then(res => ElMessage.success(res.message))
}

const handleCoverClick = () => {
  const action = ['edit', 'playlist', 'cover'].includes(coverClickAction.value)
      ? coverClickAction.value
      : 'playlist'
  emit(action, props.item)
}

const openBgmUrl = it => {
  if (it.bgmUrl?.length) {
    window.open(it.bgmUrl, '_blank', 'noopener')
    return
  }
  if (it.title?.length) {
    let title = it.title.replace(/ ?\((19|20)\d{2}\)/g, "").trim()
    title = title.replace(/ ?\[tmdbid=(\d+)]/g, "").trim()
    window.open(`https://bgm.tv/subject_search/${encodeURIComponent(title)}?cat=2`, '_blank', 'noopener')
  }
}

const emit = defineEmits(['edit', 'playlist', 'cover', 'del', 'rate'])
</script>

<style scoped>
.cover-card {
  min-width: 0;
}

.cover-image-container {
  position: relative;
  width: 100%;
  aspect-ratio: 2 / 3;
  overflow: hidden;
  border: 1px solid var(--app-border, var(--el-border-color-light));
  border-radius: 12px;
  background-color: var(--el-fill-color-light);
  transition: border-color 0.22s ease, box-shadow 0.24s ease, transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.cover-image-container:not(.is-disabled):hover {
  border-color: var(--app-border-hover, var(--el-border-color));
  box-shadow: 0 12px 28px rgba(0, 0, 0, 0.28);
}

.cover-image-container:after {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: linear-gradient(
      180deg,
      rgba(0, 0, 0, 0.02) 30%,
      rgba(0, 0, 0, 0.3) 56%,
      rgba(0, 0, 0, 0.72) 78%,
      rgba(0, 0, 0, 0.92) 100%
  );
}

.cover-image {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
  cursor: pointer;
  transition: filter 0.22s ease, transform 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.cover-image-container:not(.is-disabled):hover .cover-image {
  transform: scale(1.045);
}

.cover-image-container.is-disabled .cover-image {
  filter: grayscale(1) brightness(0.58);
}

.cover-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary);
  font-size: 28px;
}

.cover-score {
  position: absolute;
  right: 8px;
  top: 8px;
  z-index: 3;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 3px;
  min-width: 24px;
  height: 22px;
  padding: 0 7px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 999px;
  color: #fbbf24;
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1;
  cursor: pointer;
  background: rgba(12, 16, 24, 0.62);
  backdrop-filter: blur(10px) saturate(140%);
  -webkit-backdrop-filter: blur(10px) saturate(140%);
  transition: background-color 0.18s ease, transform 0.18s ease, border-color 0.18s ease;
}

.cover-score:hover {
  background: rgba(12, 16, 24, 0.82);
  border-color: rgba(251, 191, 36, 0.45);
  transform: scale(1.05);
}

.cover-score-star {
  font-size: 10px;
  line-height: 1;
}

.cover-top-badges {
  position: absolute;
  left: 8px;
  top: 8px;
  z-index: 3;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  pointer-events: none;
}

.cover-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 6px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  color: rgba(255, 255, 255, 0.92);
  font-size: 10px;
  font-weight: 600;
  line-height: 1;
  white-space: nowrap;
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
}

.cover-badge.is-disabled {
  background: rgba(60, 64, 72, 0.82);
}

.cover-badge.is-standby {
  background: rgba(12, 16, 24, 0.56);
  color: #93c5fd;
  border-color: rgba(147, 197, 253, 0.28);
}

.cover-overlay {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  min-height: 98px;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: 40px 9px 11px;
  box-sizing: border-box;
}

.cover-progress {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 2;
  height: 3px;
  background: rgba(255, 255, 255, 0.16);
  pointer-events: none;
}

.cover-progress-fill {
  display: block;
  height: 100%;
  border-radius: 0 999px 999px 0;
  background: linear-gradient(90deg, var(--el-color-primary), color-mix(in srgb, var(--el-color-primary) 65%, #38bdf8));
  transition: width 0.3s ease;
}

.cover-actions {
  position: absolute;
  right: 6px;
  bottom: 6px;
  z-index: 3;
  opacity: 0;
  transform: translateY(4px);
  pointer-events: none;
  transition: opacity 0.16s ease, transform 0.16s ease;
}

.cover-card:hover .cover-actions,
.cover-actions.is-open {
  opacity: 1;
  transform: translateY(0);
  pointer-events: auto;
}

.cover-action-button {
  width: 30px;
  height: 30px;
  color: var(--el-text-color-primary);
  background-color: var(--el-bg-color-overlay);
  box-shadow: var(--el-box-shadow-light);
}

.cover-title {
  width: 100%;
  display: -webkit-box;
  align-self: flex-start;
  text-align: left;
  line-height: 1.35;
  font-weight: 600;
  cursor: pointer;
  color: #ffffff;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.7);
}

.cover-meta {
  display: grid;
  gap: 2px;
  margin-top: 5px;
}

.cover-meta-line {
  min-width: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0 8px;
  max-width: 100%;
  color: rgba(255, 255, 255, 0.86);
  font-size: 12px;
  line-height: 1.4;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.7);
}

.cover-below-meta {
  margin-top: 7px;
  padding: 0 2px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  width: 100%;
  min-height: 20px;
}

.cover-below-left {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.cover-type-pill {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 5px;
  border-radius: 5px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.03em;
  line-height: 1;
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
}

.cover-type-pill.is-ova {
  color: #c084fc;
  background: rgba(192, 132, 252, 0.16);
}

.cover-episode-text {
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-regular);
  white-space: nowrap;
}

.cover-update-text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.cover-meta-fixed {
  flex-shrink: 0;
}

.cover-subgroup {
  flex: 1 1 auto;
  min-width: 0;
  overflow-wrap: anywhere;
}

@media (hover: none), (max-width: 800px) {
  .cover-actions {
    opacity: 1;
    transform: translateY(0);
    pointer-events: auto;
  }
}
</style>
