<template>
  <div ref="pageRef" class="theater-page">
    <EditAniView ref="editAniRef" @load="loadDetail"/>

    <!-- 剧集完整简介弹窗 -->
    <el-dialog
        v-model="plotDialogVisible"
        append-to-body
        align-center
        width="min(580px, calc(100vw - 32px))"
        class="plot-detail-dialog"
        title="剧情简介">
      <div class="plot-dialog-body">
        <div class="plot-dialog-header">
          <img
              v-if="posterUrl"
              :src="posterUrl"
              :alt="detail.title"
              class="plot-dialog-poster"/>
          <div class="plot-dialog-meta">
            <div class="plot-dialog-title">{{ detail.title }}</div>
            <div class="plot-dialog-tags">
              <span class="hero-outline-badge">{{ detail.seasonTitle || `第 ${detail.season || 1} 季` }}</span>
              <span v-if="genreText" class="plot-dialog-genre">{{ genreText }}</span>
            </div>
            <div class="plot-dialog-sub">
              <span v-if="detail.rating > 0" class="meta-rating">
                <el-icon><StarFilled/></el-icon>
                <span>{{ Number(detail.rating).toFixed(1) }}</span>
              </span>
              <span v-if="heroMetaText">{{ heroMetaText }}</span>
            </div>
          </div>
        </div>

        <div class="plot-dialog-scroll">
          <p v-for="(para, idx) in plotParagraphs" :key="idx" class="plot-dialog-para">
            {{ para }}
          </p>
        </div>
      </div>
    </el-dialog>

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
      <!-- 顶部返回按钮（展开播放器时在旁展示小 Logo） -->
      <header class="theater-topbar">
        <button type="button" class="circle-icon-btn" title="返回" @click="goBack">
          <el-icon><ArrowLeft/></el-icon>
        </button>
        <img
            v-if="activePlayItem && logoUrl"
            :src="logoUrl"
            :alt="detail.title"
            class="theater-clearlogo"/>
      </header>

      <!-- 骨架屏加载态（与沉浸式底栏 Hero + 剧集墙 1:1 对齐） -->
      <div v-if="loading" class="theater-skeleton" aria-busy="true">
        <section class="hero-cinematic">
          <el-skeleton animated class="hero-left-col">
            <template #template>
              <el-skeleton-item variant="rect" class="sk-logo"/>
              <div class="sk-tool-grid">
                <el-skeleton-item variant="rect" class="sk-tool-btn"/>
                <el-skeleton-item variant="rect" class="sk-tool-btn"/>
                <el-skeleton-item variant="rect" class="sk-tool-btn"/>
              </div>
              <el-skeleton-item variant="rect" class="sk-play-wide"/>
            </template>
          </el-skeleton>

          <el-skeleton animated class="hero-right-col">
            <template #template>
              <div class="sk-meta-row">
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 58px;"/>
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 140px;"/>
              </div>
              <div class="sk-plot-lines">
                <el-skeleton-item variant="text" style="width: 96%; height: 14px;"/>
                <el-skeleton-item variant="text" style="width: 82%; height: 14px;"/>
              </div>
              <div class="sk-meta-row">
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 52px;"/>
                <el-skeleton-item variant="rect" class="sk-meta-pill" style="width: 48px;"/>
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

        <!-- 沉浸式剧场底部双栏 Hero（大剧照在上，左下 Logo+操作按钮，右下元信息+简介） -->
        <section v-else class="hero-cinematic">
          <div class="hero-left-col">
            <div class="hero-brand-wrap">
              <img
                  v-if="logoUrl"
                  :src="logoUrl"
                  :alt="detail.title"
                  class="hero-clearlogo"/>
              <h1 v-else class="hero-title">{{ detail.title }}</h1>
            </div>

            <div class="hero-tool-row">
              <button
                  type="button"
                  class="hero-tool-btn"
                  title="编辑订阅"
                  @click="handleMoreCommand('edit')">
                <el-icon><Edit/></el-icon>
              </button>
              <button
                  type="button"
                  class="hero-tool-btn"
                  title="立即刮削元数据"
                  @click="handleMoreCommand('scrape')">
                <el-icon><MagicStick/></el-icon>
              </button>
              <button
                  type="button"
                  class="hero-tool-btn"
                  title="刷新视频列表"
                  @click="handleMoreCommand('refresh')">
                <el-icon><Refresh/></el-icon>
              </button>
            </div>

            <button
                type="button"
                class="hero-play-wide-btn"
                :disabled="!items.length"
                @click="playPrimary">
              <el-icon><CaretRight/></el-icon>
              <span>{{ playButtonLabel }}</span>
            </button>
          </div>

          <div class="hero-right-col">
            <div class="hero-tag-line">
              <span class="hero-outline-badge">{{ detail.seasonTitle || `第 ${detail.season || 1} 季` }}</span>
              <span v-if="genreText" class="hero-genre-text">{{ genreText }}</span>
              <span v-else-if="detail.ani.subgroup" class="hero-genre-text">{{ detail.ani.subgroup }}</span>
            </div>

            <div v-if="detail.plot || detail.title" class="hero-plot-wrap">
              <p
                  class="hero-plot"
                  :class="{ 'is-clickable': Boolean(detail.plot) }"
                  :title="detail.plot ? '点击查看完整简介' : undefined"
                  @click="detail.plot && (plotDialogVisible = true)">
                <span v-if="detail.title" class="hero-plot-prefix">「{{ detail.title }}」</span>{{ detail.plot }}
              </p>
            </div>

            <div class="hero-score-line">
              <span v-if="detail.rating > 0" class="meta-rating">
                <el-icon><StarFilled/></el-icon>
                <span>{{ Number(detail.rating).toFixed(1) }}</span>
              </span>
              <span v-if="heroMetaText" class="meta-chip">{{ heroMetaText }}</span>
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
                :class="{
                  'is-playing': activePlayItem?.filename === item.filename,
                  'is-selected': !activePlayItem && primaryTargetItem?.filename === item.filename
                }"
                role="button"
                tabindex="0"
                @click="selectEpisode(item)"
                @keydown.enter="selectEpisode(item)">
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

        <!-- 选中集媒体信息区（无框通透排版，与剧场页整体风格统一） -->
        <section v-if="mediaInfoItem" class="media-info-section">
          <div class="media-info-head">
            <div class="media-info-head-left">
              <h2 class="episodes-title">媒体信息</h2>
              <span class="episodes-count">
                {{ formatEpisodeBadge(mediaInfoItem) }}
                <template v-if="mediaInfoItem.episodeTitle"> · {{ mediaInfoItem.episodeTitle }}</template>
              </span>
            </div>
            <div class="media-info-actions">
              <button
                  type="button"
                  class="stage-btn"
                  @click="copyMediaText(mediaInfoItem.filename, '已复制文件路径')">
                <el-icon><CopyDocument/></el-icon>
                <span>复制路径</span>
              </button>
              <button
                  type="button"
                  class="stage-btn"
                  @click="copyMediaText(toApiFile(mediaInfoItem.filename), '已复制播放链接')">
                <el-icon><Link/></el-icon>
                <span>复制链接</span>
              </button>
            </div>
          </div>

          <p v-if="mediaInfoItem.overview" class="media-info-overview">
            {{ mediaInfoItem.overview }}
          </p>

          <dl class="media-info-grid">
            <div class="media-info-item">
              <dt>封装格式</dt>
              <dd class="is-mono">{{ (mediaInfoItem.extName || '-').toUpperCase() }}</dd>
            </div>
            <div class="media-info-item">
              <dt>文件大小</dt>
              <dd class="is-mono">{{ mediaInfoItem.formatSize || '-' }}</dd>
            </div>
            <div v-if="mediaInfoItem.runtime" class="media-info-item">
              <dt>时长</dt>
              <dd>{{ mediaInfoItem.runtime }} 分钟</dd>
            </div>
            <div v-if="mediaInfoItem.aired" class="media-info-item">
              <dt>播出日期</dt>
              <dd>{{ formatAiredDate(mediaInfoItem.aired) }}</dd>
            </div>
            <div v-if="mediaInfoItem.lastModify" class="media-info-item">
              <dt>修改时间</dt>
              <dd class="is-mono">{{ formatTime(mediaInfoItem.lastModify) }}</dd>
            </div>
            <div class="media-info-item is-wide">
              <dt>文件名</dt>
              <dd class="is-mono is-wrap">{{ mediaInfoItem.name }}</dd>
            </div>
            <div class="media-info-item is-full">
              <dt>完整路径</dt>
              <dd class="is-mono is-wrap">{{ mediaInfoItem.filename }}</dd>
            </div>
          </dl>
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
import {useClipboard, useLocalStorage} from "@vueuse/core";
import dayjs from "dayjs";
import {ElMessage} from "element-plus";
import {
  ArrowLeft,
  ArrowRight,
  CaretRight,
  Close,
  CopyDocument,
  Edit,
  Film,
  Grid,
  Link,
  MagicStick,
  Refresh,
  StarFilled,
  VideoPlay
} from "@element-plus/icons-vue";
import EditAniView from "@/view/home/EditAniView.vue";
import {toApiFile} from "@/js/global.js";
import {fromNow, formatTime} from "@/js/format.js";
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
const plotDialogVisible = ref(false)
const detail = ref({})
const episodeLayout = useLocalStorage('ani-rss-play-episode-layout', 'rail')

const MoviPlayerView = defineAsyncComponent(() => import("./MoviPlayerView.vue"))

const activePlayItem = ref(null)
const selectedFilename = ref('')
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
const genreText = computed(() => (detail.value.genres || []).join(' · '))
const plotParagraphs = computed(() =>
    String(detail.value.plot || '')
        .split(/\r?\n+/)
        .map(line => line.trim())
        .filter(Boolean)
)
const premieredText = computed(() => {
  const raw = detail.value.premiered || detail.value.ani?.releaseDate
  if (raw) {
    return formatAiredDate(raw)
  }
  return detail.value.year ? `${detail.value.year}年` : ''
})

const heroMetaText = computed(() => {
  const parts = []
  if (premieredText.value) parts.push(premieredText.value)
  if (detail.value.runtime > 0) parts.push(`${detail.value.runtime}分钟`)
  const episodeCount = Math.max(detail.value.ani?.totalEpisodeNumber || 0, items.value.length)
  if (episodeCount > 0) parts.push(`${episodeCount}集`)
  if (detail.value.ani?.subgroup && genreText.value) parts.push(detail.value.ani.subgroup)
  return parts.join(' · ')
})

const lastPlayedItem = computed(() => {
  const aniId = detail.value.ani?.id
  const savedFilename = aniId ? lastPlayedMap.value[aniId] : ''
  if (!savedFilename || !items.value.length) return null
  return items.value.find(it => it.filename === savedFilename) || null
})

const primaryTargetItem = computed(() => {
  if (selectedFilename.value) {
    const matched = items.value.find(it => it.filename === selectedFilename.value)
    if (matched) return matched
  }
  return lastPlayedItem.value || items.value[0] || null
})

const {copy: copyToClipboard} = useClipboard({legacy: true})

const mediaInfoItem = computed(() => activePlayItem.value || primaryTargetItem.value)

const copyMediaText = async (value, tip) => {
  if (!value) return
  await copyToClipboard(value)
  ElMessage.success(tip)
}

const playButtonLabel = computed(() => {
  const target = primaryTargetItem.value
  if (!target) return '暂无可播放'
  if (lastPlayedItem.value?.filename === target.filename) {
    return `继续播放 · ${formatEpisodeBadge(target)}`
  }
  return `播放 · ${formatEpisodeBadge(target)}`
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
  plotDialogVisible.value = false
  activePlayItem.value = null
  selectedFilename.value = ''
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

const selectEpisode = item => {
  if (!item?.filename) return
  selectedFilename.value = item.filename
  // 已展开播放器时点击剧集直接切集；未展开时仅选中并同步主播放按钮与 Hero 信息
  if (activePlayItem.value) {
    playEpisode(item)
  }
}

const playEpisode = item => {
  const aniId = detail.value.ani?.id
  if (aniId && item?.filename) {
    selectedFilename.value = item.filename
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
  const target = primaryTargetItem.value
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
  background-position: center 18%;
  opacity: 0.72;
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, 0.72) 56%, transparent 98%);
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, 0.72) 56%, transparent 98%);
}

.theater-global-vignette {
  position: absolute;
  inset: 0;
  background:
      linear-gradient(
          90deg,
          color-mix(in srgb, var(--body-background-color) 42%, transparent) 0%,
          color-mix(in srgb, var(--body-background-color) 10%, transparent) 48%,
          color-mix(in srgb, var(--body-background-color) 26%, transparent) 100%
      ),
      linear-gradient(
          180deg,
          color-mix(in srgb, var(--body-background-color) 14%, transparent) 0%,
          transparent 34%,
          color-mix(in srgb, var(--body-background-color) 76%, transparent) 66%,
          var(--body-background-color) 92%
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

/* 沉浸式底部双栏 Hero */
.hero-cinematic {
  min-height: clamp(320px, 46vh, 460px);
  padding-top: clamp(96px, 20vh, 210px);
  display: flex;
  align-items: flex-end;
  gap: 32px;
}

.hero-left-col {
  width: 288px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.hero-brand-wrap {
  display: flex;
  align-items: flex-end;
  justify-content: center;
  min-height: 52px;
  padding-bottom: 4px;
}

.hero-clearlogo {
  max-height: 112px;
  max-width: 100%;
  object-fit: contain;
  object-position: center bottom;
  filter: drop-shadow(0 6px 20px rgba(0, 0, 0, 0.45));
}

.hero-title {
  margin: 0;
  font-size: clamp(24px, 2.8vw, 34px);
  font-weight: 750;
  line-height: 1.22;
  text-align: center;
  color: var(--el-text-color-primary);
  text-shadow: 0 2px 16px color-mix(in srgb, var(--body-background-color) 75%, transparent);
}

.hero-tool-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}

.hero-tool-btn {
  height: 40px;
  border-radius: 12px;
  border: 1px solid color-mix(in srgb, var(--el-text-color-primary) 14%, transparent);
  background: color-mix(in srgb, var(--el-bg-color) 86%, transparent);
  color: var(--el-text-color-primary);
  font-size: 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  backdrop-filter: blur(12px);
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.16);
  transition: transform 0.16s ease, background 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}

.hero-tool-btn:hover {
  transform: translateY(-1px);
  background: var(--el-bg-color);
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}

.hero-play-wide-btn {
  width: 100%;
  height: 44px;
  border-radius: 12px;
  border: none;
  background: var(--el-text-color-primary);
  color: var(--el-bg-color);
  font-size: 14.5px;
  font-weight: 650;
  letter-spacing: 0.02em;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.28);
  transition: transform 0.16s ease, opacity 0.16s ease, box-shadow 0.16s ease;
}

.hero-play-wide-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  opacity: 0.92;
  box-shadow: 0 10px 28px rgba(0, 0, 0, 0.34);
}

.hero-play-wide-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.hero-right-col {
  flex: 1;
  min-width: 0;
  padding-bottom: 2px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hero-tag-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.hero-outline-badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 5px;
  border: 1px solid color-mix(in srgb, var(--el-text-color-primary) 34%, transparent);
  background: color-mix(in srgb, var(--body-background-color) 32%, transparent);
  font-size: 11.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.hero-genre-text {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--el-text-color-primary);
  opacity: 0.92;
}

.hero-plot-wrap {
  max-width: 860px;
}

.hero-plot {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.72;
  color: var(--el-text-color-regular);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  transition: color 0.16s ease;
}

.hero-plot.is-clickable {
  cursor: pointer;
}

.hero-plot.is-clickable:hover {
  color: var(--el-text-color-primary);
}

.hero-plot-prefix {
  color: var(--el-text-color-primary);
  font-weight: 550;
}

.plot-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.plot-dialog-header {
  display: flex;
  align-items: center;
  gap: 14px;
}

.plot-dialog-poster {
  width: 64px;
  aspect-ratio: 2 / 3;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  flex-shrink: 0;
}

.plot-dialog-meta {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.plot-dialog-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  line-height: 1.35;
}

.plot-dialog-tags {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.plot-dialog-genre {
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.plot-dialog-sub {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.plot-dialog-scroll {
  max-height: 46vh;
  overflow-y: auto;
  padding: 14px 16px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.plot-dialog-para {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.78;
  color: var(--el-text-color-regular);
}

.hero-score-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  padding-top: 2px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.meta-rating {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-weight: 650;
  color: #f59e0b;
}

.meta-chip {
  font-variant-numeric: tabular-nums;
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

.ep-card.is-playing .ep-thumb-box,
.ep-card.is-selected .ep-thumb-box {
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

/* 选中集媒体信息区（单层轻毛玻璃框，内部无嵌套方框） */
.media-info-section {
  margin-top: 4px;
  padding: 18px 20px;
  border-radius: var(--app-card-radius);
  border: 1px solid var(--app-border);
  background: color-mix(in srgb, var(--app-surface) 72%, transparent);
  backdrop-filter: blur(12px);
  box-shadow: var(--app-inner-highlight);
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.media-info-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.media-info-head-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
  min-width: 0;
  flex-wrap: wrap;
}

.media-info-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.media-info-overview {
  margin: 0;
  max-width: 960px;
  font-size: 13px;
  line-height: 1.72;
  color: var(--el-text-color-regular);
}

.media-info-grid {
  margin: 0;
  padding-top: 14px;
  border-top: 1px solid color-mix(in srgb, var(--el-text-color-primary) 8%, transparent);
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 14px 28px;
}

.media-info-item {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.media-info-item.is-wide {
  grid-column: span 2;
}

.media-info-item.is-full {
  grid-column: 1 / -1;
}

.media-info-item dt {
  font-size: 11.5px;
  font-weight: 500;
  color: var(--el-text-color-secondary);
  letter-spacing: 0.02em;
}

.media-info-item dd {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-primary);
  opacity: 0.92;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.media-info-item dd.is-mono {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-variant-numeric: tabular-nums;
}

.media-info-item dd.is-wrap {
  white-space: normal;
  word-break: break-all;
  line-height: 1.55;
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

.sk-logo {
  width: 210px;
  height: 76px;
  margin: 0 auto;
  border-radius: 10px;
}

.sk-tool-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-top: 14px;
}

.sk-tool-btn {
  height: 40px;
  border-radius: 12px;
}

.sk-play-wide {
  width: 100%;
  height: 44px;
  border-radius: 12px;
  margin-top: 12px;
}

.sk-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 10px;
}

.sk-meta-pill {
  height: 16px;
  border-radius: 5px;
}

.sk-plot-lines {
  max-width: 820px;
  margin-top: 12px;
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

  .hero-cinematic {
    min-height: auto;
    padding-top: 110px;
    flex-direction: column;
    align-items: stretch;
    gap: 18px;
  }

  .hero-left-col {
    width: 100%;
  }

  .hero-brand-wrap {
    justify-content: center;
  }

  .hero-clearlogo {
    max-height: 84px;
    object-position: center bottom;
  }

  .hero-title {
    text-align: center;
  }

  .sk-logo {
    margin: 0 auto;
  }

  .ep-card {
    width: 224px;
  }
}
</style>
