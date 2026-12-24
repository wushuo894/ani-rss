<template>
  <div ref="pageRef" class="theater-page">
    <EditAniView ref="editAniRef" @load="loadDetail"/>

    <!-- 全屏 Backdrop 背景层（置于 body 层并位于 app-shell 之下，让左侧透明边栏与主区无缝共享同一张剧照） -->
    <Teleport to="body">
      <div v-if="backdropUrl" class="theater-global-bg" aria-hidden="true">
        <div
            class="theater-global-backdrop"
            :style="{ backgroundImage: `url('${backdropUrl}')` }"/>
        <div class="theater-global-vignette"/>
      </div>
    </Teleport>

    <div class="theater-content">
      <!-- 顶部返回与透明标题 Logo -->
      <header class="theater-topbar">
        <button type="button" class="circle-icon-btn" title="返回" @click="goBack">
          <el-icon><ArrowLeft/></el-icon>
        </button>
        <img
            v-if="logoUrl"
            :src="logoUrl"
            :alt="detail.title"
            class="theater-clearlogo"/>
      </header>

      <!-- 骨架屏加载态（与真实剧场页 1:1 布局对齐，避免加载完成瞬间跳动） -->
      <div v-if="loading" class="theater-skeleton" aria-busy="true">
        <section class="hero-section">
          <el-skeleton animated class="hero-poster-wrap">
            <template #template>
              <el-skeleton-item variant="rect" class="sk-poster"/>
            </template>
          </el-skeleton>

          <el-skeleton animated class="hero-info">
            <template #template>
              <el-skeleton-item variant="rect" class="sk-title"/>
              <div class="sk-meta-row">
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 48px;"/>
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 44px;"/>
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 56px;"/>
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 96px;"/>
              </div>
              <div class="sk-actions-row">
                <el-skeleton-item variant="rect" class="sk-play-btn"/>
                <el-skeleton-item variant="circle" class="sk-circle-btn"/>
              </div>
              <div class="sk-plot-lines">
                <el-skeleton-item variant="text" style="width: 94%; height: 14px;"/>
                <el-skeleton-item variant="text" style="width: 88%; height: 14px;"/>
                <el-skeleton-item variant="text" style="width: 66%; height: 14px;"/>
              </div>
            </template>
          </el-skeleton>
        </section>

        <section class="episodes-section">
          <div class="episodes-head">
            <el-skeleton animated class="sk-head-left">
              <template #template>
                <div class="sk-head-row">
                  <el-skeleton-item variant="rect" style="width: 72px; height: 22px; border-radius: 6px;"/>
                  <el-skeleton-item variant="text" style="width: 64px; height: 14px;"/>
                </div>
              </template>
            </el-skeleton>
            <el-skeleton animated class="sk-head-right">
              <template #template>
                <div class="sk-head-row">
                  <el-skeleton-item variant="rect" style="width: 62px; height: 32px; border-radius: 999px;"/>
                  <template v-if="episodeLayout === 'rail'">
                    <el-skeleton-item variant="circle" style="width: 32px; height: 32px;"/>
                    <el-skeleton-item variant="circle" style="width: 32px; height: 32px;"/>
                  </template>
                </div>
              </template>
            </el-skeleton>
          </div>

          <div :class="episodeLayout === 'grid' ? 'episode-grid' : 'episode-rail'">
            <div v-for="i in 6" :key="i" class="ep-card is-skeleton">
              <el-skeleton animated>
                <template #template>
                  <el-skeleton-item variant="rect" class="sk-thumb"/>
                  <div class="sk-ep-body">
                    <el-skeleton-item variant="text" style="width: 76%; height: 15px;"/>
                    <el-skeleton-item variant="text" style="width: 46%; height: 12px;"/>
                    <el-skeleton-item variant="text" style="width: 96%; height: 12px; margin-top: 3px;"/>
                    <el-skeleton-item variant="text" style="width: 72%; height: 12px;"/>
                  </div>
                </template>
              </el-skeleton>
            </div>
          </div>
        </section>
      </div>

      <!-- 主内容 -->
      <template v-else-if="detail.ani">
        <!-- 内嵌剧场播放舞台（选中剧集后原地展开，不再弹窗） -->
        <section v-if="activePlayItem" class="player-stage-card">
          <div class="player-stage-head">
            <div class="player-stage-meta">
              <span class="playing-dot" aria-hidden="true"/>
              <span class="player-stage-title" :title="episodeDisplayTitle(activePlayItem)">
                {{ detail.title }} · {{ episodeDisplayTitle(activePlayItem) }}
              </span>
              <span class="player-stage-sub">{{ activePlayItem.formatSize }}</span>
            </div>
            <div class="player-stage-actions">
              <button
                  type="button"
                  class="stage-btn"
                  :disabled="!prevPlayItem"
                  title="上一集"
                  @click="prevPlayItem && playEpisode(prevPlayItem)">
                <el-icon><ArrowLeft/></el-icon>
                <span>上一集</span>
              </button>
              <button
                  type="button"
                  class="stage-btn"
                  :disabled="!nextPlayItem"
                  title="下一集"
                  @click="nextPlayItem && playEpisode(nextPlayItem)">
                <span>下一集</span>
                <el-icon><ArrowRight/></el-icon>
              </button>
              <button
                  type="button"
                  class="stage-btn is-close"
                  title="收起播放器"
                  @click="closePlayer">
                <el-icon><Close/></el-icon>
                <span>收起</span>
              </button>
            </div>
          </div>

          <div class="player-stage-body">
            <MoviPlayerView
                :key="activePlayItem.filename"
                :playItem="activePlayItem"
                :playerInstalled="Boolean(detail.playerInstalled)"/>
          </div>
        </section>

        <!-- Hero 头部信息（未展开播放器时展示） -->
        <section v-else class="hero-section">
          <div class="hero-poster-wrap">
            <img
                v-if="posterUrl"
                :src="posterUrl"
                :alt="detail.title"
                class="hero-poster"/>
            <div v-else class="hero-poster is-empty">
              <el-icon><VideoPlay/></el-icon>
            </div>
          </div>

          <div class="hero-info">
            <div class="hero-title-row">
              <h1 class="hero-title">{{ detail.title }}</h1>
            </div>

            <div class="hero-meta-row">
              <span v-if="detail.rating > 0" class="meta-rating">
                <el-icon><StarFilled/></el-icon>
                <span>{{ Number(detail.rating).toFixed(1) }}</span>
              </span>
              <span v-if="detail.year" class="meta-item">{{ detail.year }}</span>
              <span class="meta-item">{{ detail.seasonTitle || `第 ${detail.season || 1} 季` }}</span>
              <span v-if="genreText" class="meta-item">{{ genreText }}</span>
              <span v-else-if="detail.ani.subgroup" class="meta-item">{{ detail.ani.subgroup }}</span>
            </div>

            <div class="hero-actions">
              <el-button
                  type="primary"
                  round
                  size="large"
                  :disabled="!items.length"
                  @click="playPrimary">
                <el-icon class="el-icon--left"><CaretRight/></el-icon>
                <span>{{ playButtonLabel }}</span>
              </el-button>

              <el-dropdown trigger="click" @command="handleMoreCommand">
                <button type="button" class="circle-icon-btn" title="更多操作">
                  <el-icon><MoreFilled/></el-icon>
                </button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="edit" icon="Edit">编辑订阅</el-dropdown-item>
                    <el-dropdown-item command="scrape" icon="MagicStick">立即刮削元数据</el-dropdown-item>
                    <el-dropdown-item command="refresh" icon="Refresh">刷新视频列表</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>

            <div v-if="detail.plot" class="hero-plot-wrap">
              <p class="hero-plot" :class="{ 'is-expanded': plotExpanded }">
                {{ detail.plot }}
              </p>
              <button
                  v-if="detail.plot.length > 110"
                  type="button"
                  class="plot-toggle-btn"
                  @click="plotExpanded = !plotExpanded">
                {{ plotExpanded ? '收起' : '更多' }}
              </button>
            </div>
          </div>
        </section>

        <!-- 下方已下载剧集横向卡片墙 -->
        <section class="episodes-section">
          <div class="episodes-head">
            <div class="episodes-head-left">
              <h2 class="episodes-title">{{ detail.seasonTitle || `第 ${detail.season || 1} 季` }}</h2>
              <span class="episodes-count">已下载 {{ items.length }} 集</span>
            </div>

            <div v-if="items.length > 0" class="rail-controls">
              <div class="layout-switch" role="group" aria-label="切换剧集布局">
                <button
                    type="button"
                    class="layout-switch-btn"
                    :class="{ 'is-active': episodeLayout === 'rail' }"
                    title="横向滚动"
                    @click="episodeLayout = 'rail'">
                  <el-icon><Film/></el-icon>
                </button>
                <button
                    type="button"
                    class="layout-switch-btn"
                    :class="{ 'is-active': episodeLayout === 'grid' }"
                    title="网格平铺"
                    @click="episodeLayout = 'grid'">
                  <el-icon><Grid/></el-icon>
                </button>
              </div>
              <template v-if="episodeLayout === 'rail'">
                <button type="button" class="rail-arrow-btn" title="向左滚动" @click="scrollRail(-1)">
                  <el-icon><ArrowLeft/></el-icon>
                </button>
                <button type="button" class="rail-arrow-btn" title="向右滚动" @click="scrollRail(1)">
                  <el-icon><ArrowRight/></el-icon>
                </button>
              </template>
            </div>
          </div>

          <div
              v-if="items.length"
              ref="railRef"
              :class="episodeLayout === 'grid' ? 'episode-grid' : 'episode-rail'"
              @wheel="handleRailWheel">
            <article
                v-for="(item, idx) in items"
                :key="item.filename || idx"
                class="ep-card"
                :class="{ 'is-playing': activePlayItem?.filename === item.filename }"
                role="button"
                tabindex="0"
                @click="playEpisode(item)"
                @keydown.enter="playEpisode(item)">
              <div class="ep-thumb-box">
                <img
                    v-if="item.thumbUrl"
                    :src="item.thumbUrl"
                    :alt="episodeDisplayTitle(item)"
                    loading="lazy"
                    class="ep-thumb"/>
                <div v-else class="ep-thumb-fallback">
                  <span class="ep-fallback-code">{{ formatEpisodeBadge(item) }}</span>
                </div>

                <span v-if="activePlayItem?.filename === item.filename" class="ep-playing-badge">
                  播放中
                </span>
                <span class="ep-size-pill">{{ item.formatSize }}</span>
                <div class="ep-play-overlay" aria-hidden="true">
                  <span class="ep-play-circle">
                    <el-icon><CaretRight/></el-icon>
                  </span>
                </div>
              </div>

              <div class="ep-body">
                <div class="ep-title" :title="episodeDisplayTitle(item)">
                  {{ episodeDisplayTitle(item) }}
                </div>
                <div class="ep-submeta">
                  <span>{{ formatEpisodeSubmeta(item) }}</span>
                </div>
                <p v-if="item.overview" class="ep-overview" :title="item.overview">
                  {{ item.overview }}
                </p>
              </div>
            </article>
          </div>

          <div v-else class="episodes-empty">
            <el-icon class="episodes-empty-icon"><VideoPlay/></el-icon>
            <div class="episodes-empty-title">暂无已下载剧集</div>
            <div class="episodes-empty-desc">当前下载目录下未扫描到可播放的视频文件，请检查下载状态或目录映射</div>
          </div>
        </section>
      </template>

      <div v-else class="episodes-empty">
        <div class="episodes-empty-title">未找到该订阅</div>
        <el-button type="primary" round @click="goBack">返回列表</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed, defineAsyncComponent, ref, watch} from "vue";
import {useRoute, useRouter} from "vue-router";
import {useLocalStorage} from "@vueuse/core";
import dayjs from "dayjs";
import {ElMessage} from "element-plus";
import {
  ArrowLeft,
  ArrowRight,
  CaretRight,
  Close,
  Film,
  Grid,
  MoreFilled,
  StarFilled,
  VideoPlay
} from "@element-plus/icons-vue";
import EditAniView from "@/view/home/EditAniView.vue";
import {toApiFile} from "@/js/global.js";
import {fromNow} from "@/js/format.js";
import * as http from "@/js/http.js";

defineOptions({
  name: 'PlayDetailView'
})

const route = useRoute()
const router = useRouter()

const pageRef = ref()
const editAniRef = ref()
const railRef = ref()

const loading = ref(true)
const plotExpanded = ref(false)
const detail = ref({})
const episodeLayout = useLocalStorage('ani-rss-play-episode-layout', 'rail')

const MoviPlayerView = defineAsyncComponent(() => import("./MoviPlayerView.vue"))

const activePlayItem = ref(null)
const lastPlayedMap = useLocalStorage('ani-rss-last-played', {})

let loadSeq = 0

const items = computed(() => {
  return (detail.value.items || []).map(it => ({
    ...it,
    thumbUrl: it.thumb ? toApiFile(it.thumb) : '',
    lastModifyFormat: fromNow(it.lastModify)
  }))
})

const posterUrl = computed(() => detail.value.poster ? toApiFile(detail.value.poster) : '')
const backdropUrl = computed(() => detail.value.backdrop ? toApiFile(detail.value.backdrop) : '')
const logoUrl = computed(() => detail.value.logo ? toApiFile(detail.value.logo) : '')
const genreText = computed(() => (detail.value.genres || []).join(' / '))

const lastPlayedItem = computed(() => {
  const aniId = detail.value.ani?.id
  const savedFilename = aniId ? lastPlayedMap.value[aniId] : ''
  if (!savedFilename || !items.value.length) return null
  return items.value.find(it => it.filename === savedFilename) || null
})

const playButtonLabel = computed(() => {
  if (!items.value.length) return '暂无可播放'
  if (lastPlayedItem.value) {
    return `继续播放 · ${formatEpisodeBadge(lastPlayedItem.value)}`
  }
  return '播放'
})

const formatEpisodeBadge = item => `第 ${item.episode} 集`

const episodeDisplayTitle = item => {
  if (item.episodeTitle) {
    return `${item.episode}. ${item.episodeTitle}`
  }
  return item.title || item.name
}

const formatAiredDate = aired => {
  if (!aired) return ''
  const parsed = dayjs(aired)
  return parsed.isValid() ? parsed.format('YYYY年M月D日') : aired
}

const formatEpisodeSubmeta = item => {
  const parts = []
  if (item.aired) {
    parts.push(formatAiredDate(item.aired))
  } else if (item.lastModifyFormat) {
    parts.push(item.lastModifyFormat)
  }
  if (item.runtime) {
    parts.push(`${item.runtime}分钟`)
  }
  return parts.join('  ')
}

const activeIndex = computed(() => {
  if (!activePlayItem.value) return -1
  return items.value.findIndex(it => it.filename === activePlayItem.value.filename)
})
const prevPlayItem = computed(() => activeIndex.value > 0 ? items.value[activeIndex.value - 1] : null)
const nextPlayItem = computed(() =>
    activeIndex.value >= 0 && activeIndex.value < items.value.length - 1
        ? items.value[activeIndex.value + 1]
        : null
)

const loadDetail = () => {
  const seq = ++loadSeq
  const id = String(route.params.id || '')
  if (!id) {
    detail.value = {}
    loading.value = false
    return
  }
  loading.value = true
  plotExpanded.value = false
  activePlayItem.value = null
  http.playDetail({id})
      .then(res => {
        if (seq !== loadSeq) return
        detail.value = res.data || {}
      })
      .catch(() => {
        if (seq !== loadSeq) return
        detail.value = {}
      })
      .finally(() => {
        if (seq !== loadSeq) return
        loading.value = false
      })
}

const playEpisode = item => {
  const aniId = detail.value.ani?.id
  if (aniId && item?.filename) {
    lastPlayedMap.value[aniId] = item.filename
  }
  activePlayItem.value = {
    ...item,
    src: toApiFile(item.filename)
  }

  // 平滑滚回顶部让内嵌播放器入镜
  const scrollContainer = pageRef.value?.closest('.app-main')
  if (scrollContainer) {
    scrollContainer.scrollTo({top: 0, behavior: 'smooth'})
  }
}

const closePlayer = () => {
  activePlayItem.value = null
}

const playPrimary = () => {
  const target = lastPlayedItem.value || items.value[0]
  if (target) {
    playEpisode(target)
  }
}

const handleMoreCommand = cmd => {
  if (cmd === 'edit') {
    editAniRef.value?.show(detail.value.ani)
  } else if (cmd === 'refresh') {
    loadDetail()
  } else if (cmd === 'scrape' && detail.value.ani) {
    http.scrape(true, detail.value.ani).then(res => {
      ElMessage.success(res.message || '刮削完成')
      loadDetail()
    })
  }
}

const scrollRail = dir => {
  const el = railRef.value
  if (!el) return
  el.scrollBy({left: dir * Math.max(320, el.clientWidth * 0.72), behavior: 'smooth'})
}

const handleRailWheel = e => {
  if (episodeLayout.value !== 'rail') return
  const el = railRef.value
  if (!el || el.scrollWidth <= el.clientWidth) return
  if (Math.abs(e.deltaY) > Math.abs(e.deltaX)) {
    e.preventDefault()
    el.scrollLeft += e.deltaY
  }
}

const goBack = () => {
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push('/subscriptions')
}

watch(() => route.params.id, loadDetail, {immediate: true})
</script>

<style>
.theater-global-bg {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  background: var(--body-background-color);
}

.theater-global-backdrop {
  position: absolute;
  inset: 0;
  background-size: cover;
  background-position: center 20%;
  opacity: 0.4;
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.95) 0%, rgba(0, 0, 0, 0.5) 64%, transparent 100%);
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.95) 0%, rgba(0, 0, 0, 0.5) 64%, transparent 100%);
}

.theater-global-vignette {
  position: absolute;
  inset: 0;
  background:
      linear-gradient(
          90deg,
          color-mix(in srgb, var(--body-background-color) 48%, transparent) 0%,
          color-mix(in srgb, var(--body-background-color) 16%, transparent) 55%,
          color-mix(in srgb, var(--body-background-color) 32%, transparent) 100%
      ),
      linear-gradient(
          180deg,
          color-mix(in srgb, var(--body-background-color) 18%, transparent) 0%,
          transparent 32%,
          color-mix(in srgb, var(--body-background-color) 88%, transparent) 92%
      );
}
</style>

<style scoped>
.theater-page {
  position: relative;
  min-height: 100%;
  width: 100%;
  color: var(--el-text-color-primary);
  overflow-x: hidden;
}

.theater-content {
  position: relative;
  z-index: 1;
  max-width: 1480px;
  margin: 0 auto;
  padding: 20px 28px 48px;
  display: flex;
  flex-direction: column;
  gap: 24px;
}

/* 顶部返回与 ClearLogo */
.theater-topbar {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 40px;
}

.circle-icon-btn {
  width: 36px;
  height: 36px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--app-surface-strong);
  color: var(--el-text-color-primary);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  backdrop-filter: blur(12px);
  transition: background 0.18s ease, border-color 0.18s ease, color 0.18s ease;
}

.circle-icon-btn:hover {
  background: var(--app-surface-hover);
  border-color: var(--app-border-hover);
  color: var(--el-color-primary);
}

.theater-clearlogo {
  max-height: 38px;
  max-width: 220px;
  object-fit: contain;
}

/* 内嵌播放舞台：与全站毛玻璃卡片完全一致 */
.player-stage-card {
  border-radius: var(--app-card-radius);
  border: 1px solid var(--app-border);
  background: var(--app-surface-strong);
  backdrop-filter: blur(16px);
  padding: 14px 16px 16px;
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.player-stage-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.player-stage-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.playing-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--el-color-primary);
  box-shadow: 0 0 8px color-mix(in srgb, var(--el-color-primary) 70%, transparent);
  flex-shrink: 0;
}

.player-stage-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.player-stage-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  flex-shrink: 0;
}

.player-stage-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.stage-btn {
  height: 30px;
  padding: 0 11px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  color: var(--el-text-color-primary);
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}

.stage-btn:hover:not(:disabled) {
  background: var(--app-surface-hover);
  border-color: var(--app-border-hover);
  color: var(--el-color-primary);
}

.stage-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.player-stage-body {
  width: 100%;
  min-height: 280px;
}

/* Hero 头部区 */
.hero-section {
  display: flex;
  align-items: flex-start;
  gap: 28px;
}

.hero-poster-wrap {
  width: 210px;
  flex-shrink: 0;
}

.hero-poster {
  width: 100%;
  aspect-ratio: 2 / 3;
  object-fit: cover;
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-shadow);
  border: 1px solid var(--app-border);
  display: block;
}

.hero-poster.is-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--app-surface);
  color: var(--el-text-color-placeholder);
  font-size: 40px;
}

.hero-info {
  flex: 1;
  min-width: 0;
  padding-top: 6px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.hero-title {
  margin: 0;
  font-size: clamp(22px, 2.8vw, 32px);
  font-weight: 700;
  line-height: 1.24;
  color: var(--el-text-color-primary);
}

.hero-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 13.5px;
  color: var(--el-text-color-regular);
}

.meta-rating {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-weight: 600;
  color: #e6a23c;
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-top: 2px;
}

.hero-plot-wrap {
  max-width: 780px;
}

.hero-plot {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--el-text-color-regular);
  display: -webkit-box;
  -webkit-line-clamp: 4;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.hero-plot.is-expanded {
  display: block;
  -webkit-line-clamp: unset;
}

.plot-toggle-btn {
  margin-top: 6px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--el-color-primary);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
}

.plot-toggle-btn:hover {
  opacity: 0.85;
}

/* 底部剧集区 */
.episodes-section {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 4px;
}

.episodes-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.episodes-head-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.episodes-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.episodes-count {
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.rail-controls {
  display: flex;
  align-items: center;
  gap: 8px;
}

.layout-switch {
  display: inline-flex;
  align-items: center;
  padding: 2px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.layout-switch-btn {
  width: 28px;
  height: 26px;
  border-radius: 999px;
  border: none;
  background: transparent;
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background 0.16s ease, color 0.16s ease;
}

.layout-switch-btn:hover {
  color: var(--el-text-color-primary);
}

.layout-switch-btn.is-active {
  background: var(--el-color-primary);
  color: #ffffff;
}

.rail-arrow-btn {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  color: var(--el-text-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}

.rail-arrow-btn:hover {
  background: var(--app-surface-hover);
  border-color: var(--app-border-hover);
  color: var(--el-color-primary);
}

.episode-rail {
  display: flex;
  gap: 16px;
  overflow-x: auto;
  padding-bottom: 10px;
  scroll-snap-type: x proximity;
  scrollbar-width: thin;
}

.episode-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(248px, 1fr));
  gap: 20px 16px;
}

.episode-grid .ep-card {
  width: 100%;
}

.ep-card {
  width: 264px;
  flex-shrink: 0;
  scroll-snap-align: start;
  display: flex;
  flex-direction: column;
  gap: 8px;
  cursor: pointer;
  outline: none;
}

.ep-thumb-box {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 12px;
  overflow: hidden;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  box-shadow: var(--app-shadow);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.ep-card:hover .ep-thumb-box {
  border-color: var(--app-border-hover);
}

.ep-thumb {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.25s ease;
}

.ep-card:hover .ep-thumb {
  transform: scale(1.04);
}

.ep-thumb-fallback {
  width: 100%;
  height: 100%;
  background: var(--el-fill-color-light);
  display: flex;
  align-items: center;
  justify-content: center;
}

.ep-fallback-code {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--el-text-color-secondary);
}

.ep-card.is-playing .ep-thumb-box {
  border-color: var(--el-color-primary);
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--el-color-primary) 50%, transparent);
}

.ep-playing-badge {
  position: absolute;
  left: 8px;
  top: 8px;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--el-color-primary);
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
}

.ep-size-pill {
  position: absolute;
  right: 8px;
  bottom: 8px;
  padding: 2px 7px;
  border-radius: 6px;
  background: rgba(15, 23, 42, 0.72);
  color: #f8fafc;
  font-size: 11px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
}

.ep-play-overlay {
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.24);
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.ep-card:hover .ep-play-overlay,
.ep-card:focus-visible .ep-play-overlay {
  opacity: 1;
}

.ep-play-circle {
  width: 42px;
  height: 42px;
  border-radius: 999px;
  background: var(--el-color-primary);
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.35);
}

.ep-body {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
  padding: 0 2px;
}

.ep-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ep-submeta {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.ep-overview {
  margin: 2px 0 0;
  font-size: 12px;
  line-height: 1.55;
  color: var(--el-text-color-regular);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.episodes-empty {
  padding: 48px 16px;
  border-radius: var(--app-card-radius);
  border: 1px dashed var(--app-border);
  background: var(--app-surface);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  text-align: center;
}

.episodes-empty-icon {
  font-size: 32px;
  color: var(--el-text-color-placeholder);
}

.episodes-empty-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.episodes-empty-desc {
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

/* 骨架屏 */
.theater-skeleton {
  display: flex;
  flex-direction: column;
  gap: 28px;
}

.theater-skeleton :deep(.el-skeleton__item) {
  background: color-mix(in srgb, var(--el-fill-color-darker) 55%, transparent);
}

.sk-poster {
  width: 100%;
  aspect-ratio: 2 / 3;
  height: auto;
  border-radius: var(--app-card-radius);
  border: 1px solid var(--app-border);
  display: block;
}

.sk-title {
  width: min(280px, 68%);
  height: 34px;
  border-radius: 8px;
}

.sk-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 14px;
}

.sk-meta-pill {
  height: 16px;
  border-radius: 5px;
}

.sk-actions-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
}

.sk-play-btn {
  width: 146px;
  height: 40px;
  border-radius: 999px;
}

.sk-circle-btn {
  width: 36px;
  height: 36px;
}

.sk-plot-lines {
  max-width: 760px;
  margin-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.sk-head-left,
.sk-head-right {
  width: auto;
}

.sk-head-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ep-card.is-skeleton {
  cursor: default;
}

.sk-thumb {
  width: 100%;
  aspect-ratio: 16 / 9;
  height: auto;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  display: block;
}

.sk-ep-body {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 10px 2px 0;
}

@media (max-width: 768px) {
  .theater-content {
    padding: 14px 16px 36px;
    gap: 18px;
  }

  .hero-section {
    flex-direction: column;
    align-items: center;
    text-align: center;
    gap: 16px;
  }

  .hero-poster-wrap {
    width: 160px;
  }

  .hero-info {
    align-items: center;
    padding-top: 0;
    width: 100%;
  }

  .hero-title-row,
  .hero-meta-row,
  .hero-actions,
  .sk-meta-row,
  .sk-actions-row {
    justify-content: center;
  }

  .sk-title {
    margin: 0 auto;
  }

  .sk-plot-lines {
    width: 100%;
  }

  .hero-plot-wrap {
    text-align: left;
  }

  .ep-card {
    width: 224px;
  }
}
</style>
