<template>
  <div class="dashboard-page app-page-layout">
    <EditAniView ref="editAniRef"/>
    <PlayListView ref="playListRef"/>
    <CoverView ref="coverRef"/>
    <DelAniView ref="delAniRef" @callback="reloadAfterDelete"/>
    <BgmRateView ref="bgmRateRef"/>
    <PageHeaderView title="首页" :subtitle="`${todayLabel} · ${todayText}`">
      <template #actions>
        <el-button :loading="refreshLoading" icon="Refresh" @click="loadAll(true)" class="auto-button dashboard-refresh-btn">
          刷新
        </el-button>
      </template>
    </PageHeaderView>
    <div class="dashboard-body app-page-content">

      <el-scrollbar class="dashboard-scrollbar hide-scrollbar">
        <div class="dashboard-content app-page-padding">
          <div class="metric-grid">
            <div class="metric-item tone-subscriptions" role="button" tabindex="0"
                 @click="router.push('/subscriptions')" @keydown.enter="router.push('/subscriptions')">
              <div class="metric-icon subscriptions">
                <el-icon>
                  <List/>
                </el-icon>
              </div>
              <div class="metric-copy">
                <el-text size="small" type="info">订阅数量</el-text>
                <div class="metric-value">{{ subscriptionTotal }}</div>
              </div>
            </div>
            <div class="metric-item tone-enabled" role="button" tabindex="0"
                 @click="router.push('/subscriptions')" @keydown.enter="router.push('/subscriptions')">
              <div class="metric-icon enabled">
                <el-icon>
                  <CircleCheck/>
                </el-icon>
              </div>
              <div class="metric-copy">
                <el-text size="small" type="info">已启用</el-text>
                <div class="metric-value">{{ enabledTotal }}</div>
              </div>
            </div>
            <div class="metric-item tone-downloading" role="button" tabindex="0"
                 @click="router.push('/downloads')" @keydown.enter="router.push('/downloads')">
              <div class="metric-icon downloading">
                <el-icon>
                  <Download/>
                </el-icon>
              </div>
              <div class="metric-copy">
                <el-text size="small" type="info">下载中</el-text>
                <div class="metric-value">{{ downloadingList.length }}</div>
              </div>
            </div>
            <div class="metric-item tone-seeding" role="button" tabindex="0"
                 @click="router.push('/downloads')" @keydown.enter="router.push('/downloads')">
              <div class="metric-icon seeding">
                <el-icon>
                  <Upload/>
                </el-icon>
              </div>
              <div class="metric-copy">
                <el-text size="small" type="info">做种中</el-text>
                <div class="metric-value">{{ seedingList.length }}</div>
              </div>
            </div>
          </div>

          <section class="dashboard-section today-section">
            <div class="today-section-content">
              <div class="section-title">
                <h3>今天的订阅</h3>
                <div class="today-heading-actions">
                  <span class="section-count">{{ aniLoading ? '…' : todayAnis.length }}</span>
                  <div v-if="!aniLoading && todayAnis.length" class="today-scroll-actions">
                    <el-button aria-label="向左滚动" bg circle text @click="scrollToday(-1)">
                      <el-icon>
                        <ArrowLeft/>
                      </el-icon>
                    </el-button>
                    <el-button aria-label="向右滚动" bg circle text @click="scrollToday(1)">
                      <el-icon>
                        <ArrowRight/>
                      </el-icon>
                    </el-button>
                  </div>
                </div>
              </div>
              <div v-if="aniLoading" class="today-track today-skeleton-track" aria-busy="true" aria-label="正在加载今天的订阅">
                <div v-for="idx in 8" :key="idx" class="today-item">
                  <AniCoverSkeletonView/>
                </div>
              </div>
              <el-empty v-else-if="!todayAnis.length" description="今天没有订阅"/>
              <div v-else ref="todayTrack" class="today-track">
                <div v-for="ani in todayAnis"
                     :key="ani.id"
                     class="today-item">
                  <AniCoverView
                      :item="ani"
                      @edit="editAniRef?.show"
                      @playlist="playListRef?.show"
                      @cover="coverRef?.show"
                      @del="delAniRef?.show"
                      @rate="bgmRateRef?.show"/>
                </div>
              </div>
            </div>
          </section>

          <section class="dashboard-section">
            <div class="section-title">
              <h3>下载中</h3>
              <span class="section-count">{{ activeTorrents.length }}</span>
            </div>
            <div v-if="!activeTorrents.length" class="dashboard-empty">
              <div class="dashboard-empty-icon">
                <el-icon>
                  <Download/>
                </el-icon>
              </div>
              <div class="dashboard-empty-title">当前无下载中任务</div>
              <div class="dashboard-empty-desc">有新番更新时会自动开始下载</div>
            </div>
            <el-table v-else :data="activeTorrents" class="dashboard-table" size="small">
              <el-table-column label="类型" width="76">
                <template #default="{ row }">
                  <el-tag :type="isDownloading(row) ? 'primary' : 'success'" size="small">
                    {{ isDownloading(row) ? '下载' : '做种' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="名称" min-width="220" prop="name" show-overflow-tooltip/>
              <el-table-column label="进度" width="150">
                <template #default="{ row }">
                  <el-progress :percentage="row.progress || 0" :show-text="false"/>
                </template>
              </el-table-column>
              <el-table-column label="大小" width="110" prop="formatSize"/>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  {{ stateLabel(row.state) }}
                </template>
              </el-table-column>
            </el-table>
          </section>

          <section class="dashboard-section">
            <div class="section-title">
              <h3>疑似停更列表</h3>
              <span class="section-count is-warning">{{ procrastinatingList.length }}</span>
            </div>
            <div v-if="!procrastinatingList.length" class="dashboard-empty">
              <div class="dashboard-empty-icon is-success">
                <el-icon>
                  <CircleCheck/>
                </el-icon>
              </div>
              <div class="dashboard-empty-title">暂无疑似停更订阅</div>
              <div class="dashboard-empty-desc">所有已启用订阅更新状态正常</div>
            </div>
            <el-table
                v-else
                :data="procrastinatingList"
                class="dashboard-table is-clickable"
                size="small"
                @row-click="row => editAniRef?.show(row)">
              <el-table-column label="订阅" min-width="140" prop="title" show-overflow-tooltip/>
              <el-table-column label="进度" width="78">
                <template #default="{ row }">
                  <span class="tabular-cell">{{ row.currentEpisodeNumber }} / {{ row.totalEpisodeNumber || '*' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="最后下载" width="116">
                <template #default="{ row }">
                  <span class="tabular-cell muted-cell">{{ row.lastDownloadTime > 0 ? fromNow(row.lastDownloadTime) : formatDate(row.releaseDate) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="间隔" width="76" align="right">
                <template #default="{ row }">
                  <span class="stalled-pill" :class="{ 'is-severe': row.procrastinatingDays >= 30 }">
                    {{ row.procrastinatingDays }} 天
                  </span>
                </template>
              </el-table-column>
            </el-table>
          </section>
        </div>
      </el-scrollbar>
    </div>
  </div>
</template>

<script setup>
import {computed, onActivated, onDeactivated, onUnmounted, ref} from "vue";
import {useRouter} from "vue-router";
import {ArrowLeft, ArrowRight, CircleCheck, Download, List, Upload} from "@element-plus/icons-vue";
import {formatDate, fromNow} from "@/js/format.js";
import * as http from "@/js/http.js";
import AniCoverView from "@/view/home/AniCoverView.vue";
import AniCoverSkeletonView from "@/view/home/AniCoverSkeletonView.vue";
import EditAniView from "@/view/home/EditAniView.vue";
import PlayListView from "@/view/play/PlayListView.vue";
import CoverView from "@/view/home/CoverView.vue";
import DelAniView from "@/view/home/DelAniView.vue";
import BgmRateView from "@/view/home/BgmRateView.vue";
import PageHeaderView from "@/view/custom/PageHeaderView.vue";

const weekLabels = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
const downloadingStates = ['forcedDL', 'downloading', 'forcedMetaDL', 'metaDL', 'stalledDL', 'checkingDL', 'queuedDL', 'allocating', 'moving']
const seedingStates = ['forcedUP', 'uploading', 'stalledUP', 'queuedUP', 'checkingUP']
const dayMs = 24 * 60 * 60 * 1000

const router = useRouter()
const refreshLoading = ref(false)
const aniLoading = ref(true)
const aniLoaded = ref(false)
const weekList = ref([])
const subscriptionTotalValue = ref(0)
const torrentsInfos = ref([])
const todayTrack = ref()
const editAniRef = ref()
const delAniRef = ref()
const coverRef = ref()
const playListRef = ref()
const bgmRateRef = ref()
const config = ref({
  procrastinatingDay: 14
})

let timer

const todayLabel = computed(() => weekLabels[new Date().getDay()])
const flatAnis = computed(() => weekList.value.flatMap(week => week.items || []))
const enabledAnis = computed(() => flatAnis.value.filter(item => item.enable))
const subscriptionTotal = computed(() => subscriptionTotalValue.value || flatAnis.value.length)
const enabledTotal = computed(() => enabledAnis.value.length)
const todayAnis = computed(() => {
  const today = weekList.value.find(week => week.weekLabel === todayLabel.value)
  return today ? (today.items || []).filter(item => item.enable) : []
})
const todayText = computed(() => {
  if (aniLoading.value && !aniLoaded.value) {
    return '加载中…'
  }
  return todayAnis.value.length ? `${todayAnis.value.length} 个订阅` : '没有订阅'
})
const downloadingList = computed(() => torrentsInfos.value.filter(isDownloading))
const seedingList = computed(() => torrentsInfos.value.filter(isSeeding))
const activeTorrents = computed(() => torrentsInfos.value.filter(item => item.state !== 'stoppedUP'))
const procrastinatingList = computed(() => {
  const threshold = Number(config.value.procrastinatingDay || 14)
  return enabledAnis.value
      .filter(item => item.procrastinating !== false)
      .filter(item => !item.totalEpisodeNumber || item.currentEpisodeNumber < item.totalEpisodeNumber)
      .map(item => {
        const time = getCompareTime(item)
        const procrastinatingDays = time ? Math.floor((Date.now() - time) / dayMs) : 0
        return {
          ...item,
          procrastinatingDays
        }
      })
      .filter(item => item.procrastinatingDays >= threshold)
      .sort((a, b) => b.procrastinatingDays - a.procrastinatingDays)
})

const getCompareTime = item => {
  if (item.lastDownloadTime > 0) {
    return item.lastDownloadTime
  }
  const releaseTime = new Date(item.releaseDate).getTime()
  return Number.isNaN(releaseTime) ? 0 : releaseTime
}

const isDownloading = item => downloadingStates.includes(item.state)
const isSeeding = item => seedingStates.includes(item.state)

const stateLabel = state => {
  const map = {
    forcedDL: '强制下载',
    downloading: '下载中',
    forcedMetaDL: '获取元数据',
    metaDL: '元数据',
    stalledDL: '下载停滞',
    queuedDL: '等待下载',
    checkingDL: '检查下载',
    allocating: '分配空间',
    moving: '移动中',
    forcedUP: '强制上传',
    uploading: '上传中',
    stalledUP: '做种中',
    queuedUP: '等待做种',
    checkingUP: '检查做种'
  }
  return map[state] || state || '未知'
}

const scrollToday = direction => {
  const track = todayTrack.value
  if (!track) {
    return
  }
  track.scrollBy({
    left: direction * Math.min(track.clientWidth * 0.75, 560),
    behavior: 'smooth'
  })
}

const loadAni = async (showSkeleton = false) => {
  if (showSkeleton || !aniLoaded.value) {
    aniLoading.value = true
  }
  try {
    const res = await http.listAni()
    weekList.value = res.data.weekList || []
    subscriptionTotalValue.value = res.data.total || 0
    aniLoaded.value = true
  } finally {
    aniLoading.value = false
  }
}

const loadConfig = async () => {
  const res = await http.config()
  config.value = res.data || config.value
}

const loadTorrents = async () => {
  const res = await http.torrentsInfos()
  torrentsInfos.value = res.data || []
}

const loadAll = async (showSkeleton = false) => {
  refreshLoading.value = true
  try {
    await Promise.all([
      loadAni(showSkeleton),
      loadConfig(),
      loadTorrents()
    ])
  } finally {
    refreshLoading.value = false
  }
}

// 删除成功后刷新首页列表、统计和下载任务，并同步缓存中的订阅页列表。
const reloadAfterDelete = async () => {
  window.$reLoadList?.()
  await loadAll()
}

const startPolling = () => {
  if (timer) {
    return
  }
  timer = setInterval(loadTorrents, 5000)
}

const stopPolling = () => {
  clearInterval(timer)
  timer = undefined
}

onActivated(() => {
  loadAll()
  startPolling()
})
onDeactivated(stopPolling)
onUnmounted(stopPolling)
</script>

<style scoped>
.dashboard-refresh-btn {
  border-color: var(--app-border);
  background: var(--app-surface);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  transition: border-color 0.18s ease, background-color 0.18s ease, transform 0.18s ease;
}

.dashboard-refresh-btn:hover {
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.metric-grid {
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.metric-item {
  position: relative;
  min-width: 0;
  overflow: hidden;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 15px 16px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  backdrop-filter: blur(16px) saturate(140%);
  -webkit-backdrop-filter: blur(16px) saturate(140%);
  cursor: pointer;
  transition: transform 0.22s cubic-bezier(0.22, 1, 0.36, 1), border-color 0.2s ease, background-color 0.2s ease;
}

.metric-item::before {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.55;
  transition: opacity 0.22s ease;
}

.metric-item.tone-subscriptions::before {
  background: radial-gradient(180px circle at 0% 0%, color-mix(in srgb, var(--el-color-primary) 16%, transparent), transparent 72%);
}

.metric-item.tone-enabled::before {
  background: radial-gradient(180px circle at 0% 0%, rgba(52, 211, 153, 0.15), transparent 72%);
}

.metric-item.tone-downloading::before {
  background: radial-gradient(180px circle at 0% 0%, rgba(251, 191, 36, 0.15), transparent 72%);
}

.metric-item.tone-seeding::before {
  background: radial-gradient(180px circle at 0% 0%, rgba(129, 140, 248, 0.15), transparent 72%);
}

.metric-item:hover {
  transform: translateY(-2px);
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.metric-item:hover::before {
  opacity: 0.9;
}

.metric-copy {
  min-width: 0;
}

.metric-icon {
  position: relative;
  z-index: 1;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 18px;
}

.metric-icon.subscriptions {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 15%, transparent);
}

.metric-icon.enabled {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.metric-icon.downloading {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
}

.metric-icon.seeding {
  color: #818cf8;
  background: rgba(129, 140, 248, 0.14);
}

.metric-value {
  margin-top: 2px;
  font-size: 26px;
  line-height: 1.15;
  font-weight: 750;
  letter-spacing: -0.025em;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-primary);
}

.dashboard-scrollbar {
  flex: 1;
  min-height: 0;
}

.dashboard-content {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  padding-top: 6px;
  padding-bottom: 28px;
}

.dashboard-section {
  min-width: 0;
  padding: 16px 18px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  backdrop-filter: blur(16px) saturate(140%);
  -webkit-backdrop-filter: blur(16px) saturate(140%);
}

.section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 14px;
}

.section-title h3 {
  font-size: 15px;
  font-weight: 650;
  letter-spacing: -0.01em;
  line-height: 1.4;
}

.section-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 24px;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.section-count.is-warning {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
  border-color: rgba(251, 191, 36, 0.24);
}

.dashboard-empty {
  min-height: 156px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 6px;
  padding: 20px 12px;
}

.dashboard-empty-icon {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
  margin-bottom: 4px;
}

.dashboard-empty-icon.is-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.12);
  border-color: rgba(52, 211, 153, 0.2);
}

.dashboard-empty-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.dashboard-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.tabular-cell {
  font-variant-numeric: tabular-nums;
}

.muted-cell {
  color: var(--el-text-color-secondary);
}

.stalled-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
}

.stalled-pill.is-severe {
  color: #f87171;
  background: rgba(248, 113, 113, 0.15);
}

.dashboard-table.is-clickable :deep(.el-table__row) {
  cursor: pointer;
}

.today-section {
  position: relative;
  grid-column: 1 / -1;
  overflow: hidden;
}

.today-section-content {
  min-width: 0;
}

.today-heading-actions,
.today-scroll-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.today-scroll-actions .el-button {
  width: 28px;
  height: 28px;
  margin-left: 0;
}

.today-track {
  min-width: 0;
  display: flex;
  gap: 12px;
  overflow-x: auto;
  overflow-y: hidden;
  margin: -4px -4px 0;
  padding: 4px 4px 12px;
  scroll-behavior: smooth;
  scroll-snap-type: x proximity;
  scrollbar-color: var(--el-border-color) transparent;
  scrollbar-width: thin;
}

.today-track::-webkit-scrollbar {
  height: 6px;
}

.today-track::-webkit-scrollbar-thumb {
  border-radius: 999px;
  background-color: var(--el-border-color);
}

.today-track::-webkit-scrollbar-track {
  background-color: transparent;
}

.today-skeleton-track {
  overflow-x: hidden;
  pointer-events: none;
}

.today-item {
  flex: 0 0 148px;
  min-width: 0;
  scroll-snap-align: start;
}

.dashboard-table {
  width: 100%;
}

@media (max-width: 900px) {
  .metric-grid,
  .dashboard-content {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 560px) {
  .dashboard-content {
    grid-template-columns: 1fr;
  }

  .metric-grid {
    grid-template-columns: 1fr 1fr;
  }

  .metric-item {
    padding: 10px;
  }

  .today-scroll-actions {
    display: none;
  }

  .today-item {
    flex-basis: 118px;
  }
}
</style>
