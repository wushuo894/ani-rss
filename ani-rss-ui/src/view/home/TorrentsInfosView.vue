<template>
  <div class="torrents-page app-page-layout">
    <PageHeaderView title="下载" :subtitle="`共 ${torrentsInfos.length} 个任务 · ${downloadingInfos.length} 个进行中`"/>
    <div class="torrents-body app-page-content">
      <div class="torrents-container">
        <div class="torrents-toolbar app-page-padding">
          <div class="torrents-tab-pills" role="tablist" aria-label="下载任务状态">
            <button
                type="button"
                class="torrents-tab-pill"
                :class="{ 'is-active': activeTab === 'downloading' }"
                @click="activeTab = 'downloading'">
              <span>下载中</span>
              <span class="torrents-tab-count is-primary">{{ downloadingInfos.length }}</span>
            </button>
            <button
                type="button"
                class="torrents-tab-pill"
                :class="{ 'is-active': activeTab === 'completed' }"
                @click="activeTab = 'completed'">
              <span>已完成</span>
              <span class="torrents-tab-count is-success">{{ completedInfos.length }}</span>
            </button>
            <button type="button" class="torrents-tab-pill"
                    :class="{ 'is-active': activeTab === 'failed' }" @click="activeTab = 'failed'">
              <span>失败</span><span class="torrents-tab-count">{{ failedInfos.length }}</span>
            </button>
          </div>
          <div class="sort-actions">
            <el-button v-if="activeTab === 'failed'" type="danger" plain
                       :disabled="!failedInfos.length || deleting" :loading="deleting"
                       @click="clearFailedTasks">清理失败任务</el-button>
            <el-dropdown trigger="click" @command="changeSortType">
              <el-button class="sort-field-button sort-glass-btn">
                <el-icon><Sort/></el-icon>
                <span>{{ currentSortLabel }}</span>
                <el-icon class="sort-field-arrow"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                      v-for="item in sortTypeList"
                      :key="item.value"
                      :command="item.value">
                    <span class="sort-option-label">{{ item.label }}</span>
                    <el-icon v-if="sortType === item.value" class="el-icon--right">
                      <Check/>
                    </el-icon>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-tooltip :content="sortOrder === 'asc' ? '正序' : '倒序'" placement="top">
              <el-button
                  :aria-label="sortOrder === 'asc' ? '正序' : '倒序'"
                  class="sort-order-button sort-glass-btn"
                  @click="toggleSortOrder">
                <el-icon>
                  <SortUp v-if="sortOrder === 'asc'"/>
                  <SortDown v-else/>
                </el-icon>
              </el-button>
            </el-tooltip>
          </div>
        </div>

        <div v-if="!activeTorrentsInfos.length" class="torrents-empty-wrap app-page-padding">
          <div class="torrents-empty-card">
            <div class="torrents-empty-icon">
              <el-icon>
                <CircleCheck v-if="activeTab === 'completed'"/>
                <Download v-else/>
              </el-icon>
            </div>
            <div class="torrents-empty-title">{{ emptyDescription }}</div>
            <div class="torrents-empty-desc">
              {{ activeTab === 'completed' ? '下载完成的任务将显示在这里'
                  : activeTab === 'failed' ? '下载失败的任务将显示在这里' : '有新番更新时会自动开始下载' }}
            </div>
          </div>
        </div>

        <el-scrollbar v-else class="torrents-scrollbar">
          <div class="torrents-list app-page-padding">
            <article
                v-for="torrentsInfo in activeTorrentsInfos"
                :key="torrentsInfo.hash || torrentsInfo.id || torrentsInfo.name"
                class="torrent-card"
                :class="`tone-${stateTone(torrentsInfo.state)}`">
              <div class="torrent-card-header">
                <el-button type="danger" plain size="small" :disabled="deleting"
                           @click="deleteTask(torrentsInfo)">删除任务</el-button>
                <h4 class="torrent-name" :title="torrentsInfo.name">{{ torrentsInfo.name }}</h4>
                <span class="torrent-state-pill" :class="`tone-${stateTone(torrentsInfo.state)}`">
                  <span class="torrent-state-dot"/>
                  {{ stateLabel(torrentsInfo.state) }}
                </span>
              </div>

              <div class="torrent-progress-row">
                <div class="torrent-progress-track" aria-hidden="true">
                  <span
                      class="torrent-progress-fill"
                      :class="`tone-${stateTone(torrentsInfo.state)}`"
                      :style="{ width: `${clampProgress(torrentsInfo.progress)}%` }"/>
                </div>
                <span class="torrent-progress-value">{{ clampProgress(torrentsInfo.progress) }}%</span>
              </div>

              <div class="torrent-footer">
                <div class="torrents-tags">
                  <span v-for="tag in torrentsInfo['tagList']" :key="tag" class="torrent-tag-chip">
                    {{ tag }}
                  </span>
                </div>
                <div class="torrents-size-info">
                  <span>{{ formatTorrentSize(torrentsInfo['completed']) }}</span>
                  <span class="size-sep">/</span>
                  <span>{{ formatTorrentSize(torrentsInfo['size']) }}</span>
                </div>
              </div>
            </article>
          </div>
        </el-scrollbar>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed, onActivated, onDeactivated, onUnmounted, ref} from "vue";
import * as http from "@/js/http.js";
import {ArrowDown, Check, CircleCheck, Download, Sort, SortDown, SortUp} from "@element-plus/icons-vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {formatSize} from "@/js/format.js";
import PageHeaderView from "@/view/custom/PageHeaderView.vue";

const activeTab = ref('downloading')
// 记录排序方式
const sortType = ref('name')
// 记录排序顺序 asc=正序, desc=倒序
const sortOrder = ref('asc')

const sortTypeList = [
  {
    label: "名称",
    value: "name",
    fun: (value) => value.sort((a, b) => a.name.localeCompare(b.name))
  },
  {
    label: "开始时间",
    value: "startTime",
    fun: (value) => value.sort((a, b) => {
      const aTime = Number(a.startTime) || 0
      const bTime = Number(b.startTime) || 0
      if (!aTime && !bTime) return 0
      if (!aTime) return 1
      if (!bTime) return -1
      return aTime - bTime
    })
  },
  {
    label: "进度",
    value: "progress",
    fun: (value) => value.sort((a, b) => b.progress - a.progress)
  }
]

let polling = false
let stopped = false

const torrentsInfos = ref([])
const deleting = ref(false)
let listRequest = 0

const completedInfos = computed(() => torrentsInfos.value.filter(isCompleted))
const failedInfos = computed(() => torrentsInfos.value.filter(item => item.state === 'error'))
const downloadingInfos = computed(() => torrentsInfos.value.filter(item => !isCompleted(item) && item.state !== 'error'))
const activeTorrentsInfos = computed(() => activeTab.value === 'completed' ? completedInfos.value
    : activeTab.value === 'failed' ? failedInfos.value : downloadingInfos.value)
const emptyDescription = computed(() => activeTab.value === 'completed' ? '当前无已完成任务'
    : activeTab.value === 'failed' ? '当前无失败任务' : '当前无下载中任务')
const currentSortLabel = computed(() => sortTypeList.find(item => item.value === sortType.value)?.label || '名称')

const isCompleted = item => item.state === 'stoppedUP'

const clampProgress = value => {
  const num = Number(value)
  if (!Number.isFinite(num)) {
    return 0
  }
  return Math.max(0, Math.min(100, Math.round(num)))
}

const stateLabel = state => {
  const map = {
    forcedDL: '强制下载',
    downloading: '下载中',
    forcedMetaDL: '获取元数据',
    metaDL: '元数据',
    stalledDL: '下载停滞',
    queuedDL: '等待下载',
    checkingDL: '校验中',
    allocating: '分配空间',
    moving: '移动中',
    forcedUP: '强制上传',
    uploading: '做种上传',
    stalledUP: '做种中',
    queuedUP: '等待做种',
    checkingUP: '校验做种',
    stoppedUP: '已完成',
    error: '失败'
  }
  return map[state] || state || '未知'
}

const stateTone = state => {
  if (state === 'error') return 'danger'
  if (['uploading', 'forcedUP', 'stalledUP', 'stoppedUP'].includes(state)) {
    return 'success'
  }
  if (['stalledDL', 'queuedDL', 'queuedUP', 'checkingDL', 'checkingUP', 'allocating', 'moving'].includes(state)) {
    return 'warning'
  }
  return 'primary'
}

const formatTorrentSize = bytes => {
  const size = Number(bytes)
  if (!Number.isFinite(size) || size < 0) {
    return '-'
  }
  return size === 0 ? '0 B' : formatSize(size)
}

const resort = () => {
  torrentsInfos.value = sortInfos(torrentsInfos.value)
}

const changeSortType = type => {
  if (sortType.value === type) {
    return
  }
  sortType.value = type
  sortOrder.value = 'asc'
  resort()
}

const toggleSortOrder = () => {
  sortOrder.value = sortOrder.value === 'asc' ? 'desc' : 'asc'
  resort()
}

const sortInfos = (infos) => {
  for (let sortTypeItem of sortTypeList) {
    let {value, fun} = sortTypeItem;
    if (value !== sortType.value) {
      continue
    }
    let sorted = fun([...infos])
    if (sortOrder.value === 'asc') return sorted
    if (sortType.value === 'startTime') {
      return sorted.filter(item => Number(item.startTime) > 0).reverse()
          .concat(sorted.filter(item => !(Number(item.startTime) > 0)))
    }
    return sorted.reverse()
  }
  return infos;
}

const loadTasks = async () => {
  const request = ++listRequest
  const res = await http.torrentsInfos()
  if (request === listRequest) {
    torrentsInfos.value = sortInfos(res.data || [])
  }
}

const removeTasks = async (ids, failedOnly, message) => {
  if (deleting.value) return
  deleting.value = true
  try {
    await ElMessageBox.confirm(message, '删除下载任务', {
      type: 'warning', confirmButtonText: '删除任务', cancelButtonText: '取消'
    })
    const res = await http.deleteDownloadTasks(ids, failedOnly)
    ++listRequest // Ignore a poll response started before deletion completed.
    const {deleted, failed} = res.data
    torrentsInfos.value = torrentsInfos.value.filter(item => !deleted.includes(taskKey(item)))
    if (failed.length) {
      ElMessage.warning(`已清理 ${deleted.length} 个任务，${failed.length} 个任务未删除，请刷新后重试`)
    } else {
      ElMessage.success(`已删除 ${deleted.length} 个任务，已下载文件保留`)
    }
    await loadTasks()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      // API errors are displayed by the shared HTTP client.
      console.warn('删除下载任务未完成', error)
    }
  } finally {
    deleting.value = false
  }
}

const taskKey = item => item.id || item.hash

const deleteTask = item => removeTasks([taskKey(item)], false,
    `删除任务“${item.name}”？正在运行的任务会停止，已下载文件和暂存文件保留。`)

const clearFailedTasks = () => removeTasks(failedInfos.value.map(taskKey), true,
    `清理当前 ${failedInfos.value.length} 个失败任务？已下载文件和暂存文件保留；已恢复下载的任务会跳过。`)

const startPolling = async () => {
  if (polling) {
    return
  }
  polling = true
  while (!stopped) {
    try {
      await loadTasks()
    } catch (_) {
    }
    await sleep(3000)
  }
  polling = false
}

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

const resumePolling = () => {
  stopped = false
  startPolling()
}

const pausePolling = () => {
  stopped = true
}

onActivated(resumePolling)
onDeactivated(pausePolling)
onUnmounted(pausePolling)
</script>

<style scoped>
.torrents-container {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.torrents-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  flex-shrink: 0;
}

.torrents-tab-pills {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
}

.torrents-tab-pill {
  height: 30px;
  padding: 0 13px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border-radius: 8px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.torrents-tab-pill:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.torrents-tab-pill.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.torrents-tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.torrents-tab-count.is-primary {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 15%, transparent);
}

.torrents-tab-count.is-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.sort-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 6px;
}

.sort-actions .el-button {
  margin-left: 0;
}

.sort-glass-btn {
  border-color: var(--app-border);
  background: var(--app-surface);
}

.sort-glass-btn:hover {
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.sort-field-button {
  min-width: 86px;
  padding: 0 11px;
}

.sort-field-arrow {
  margin-left: 6px;
  color: var(--el-text-color-placeholder);
  font-size: 12px;
}

.sort-order-button {
  width: 32px;
  height: 32px;
  padding: 0;
}

.torrents-scrollbar {
  flex: 1;
  min-height: 0;
}

.torrents-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 2px;
  padding-bottom: 24px;
}

.torrent-card {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px 18px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface-strong);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  transition: border-color 0.18s ease, transform 0.18s ease, background-color 0.18s ease;
}

.torrent-card::before {
  content: "";
  position: absolute;
  left: 0;
  top: 12px;
  bottom: 12px;
  width: 3px;
  border-radius: 0 999px 999px 0;
  background: var(--el-color-primary);
}

.torrent-card.tone-success::before {
  background: #34d399;
}

.torrent-card.tone-warning::before {
  background: #fbbf24;
}

.torrent-card:hover {
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.torrent-card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.torrent-name {
  min-width: 0;
  flex: 1;
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.45;
  color: var(--el-text-color-primary);
  overflow-wrap: anywhere;
}

.torrent-state-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 650;
  line-height: 1;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.torrent-state-pill.tone-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border-color: rgba(52, 211, 153, 0.28);
}

.torrent-state-pill.tone-warning {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
  border-color: rgba(251, 191, 36, 0.28);
}

.torrent-state-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.torrent-progress-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.torrent-progress-track {
  flex: 1;
  height: 7px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--el-fill-color-light);
}

.torrent-progress-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, var(--el-color-primary), color-mix(in srgb, var(--el-color-primary) 65%, #38bdf8));
  transition: width 0.35s cubic-bezier(0.22, 1, 0.36, 1);
}

.torrent-progress-fill.tone-success {
  background: linear-gradient(90deg, #10b981, #34d399);
}

.torrent-progress-fill.tone-warning {
  background: linear-gradient(90deg, #f59e0b, #fbbf24);
}

.torrent-progress-value {
  flex-shrink: 0;
  min-width: 40px;
  text-align: right;
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-primary);
}

.torrent-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.torrents-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.torrent-tag-chip {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.torrents-size-info {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.size-sep {
  opacity: 0.5;
}

.torrents-empty-wrap {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding-bottom: 40px;
}

.torrents-empty-card {
  width: min(100%, 420px);
  padding: 36px 24px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 6px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
}

.torrents-empty-icon {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
  margin-bottom: 6px;
}

.torrents-empty-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.torrents-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

@media (max-width: 700px) {
  .torrents-toolbar {
    flex-wrap: wrap;
    gap: 8px;
  }

  .torrent-card {
    padding: 14px 14px 14px 16px;
  }

  .torrent-card-header {
    flex-direction: column;
    gap: 8px;
  }
}
.torrent-card.tone-danger::before,
.torrent-progress-fill.tone-danger {
  background: var(--el-color-danger);
}
.torrent-state-pill.tone-danger {
  color: var(--el-color-danger);
  background: var(--el-color-danger-light-9);
}

</style>
