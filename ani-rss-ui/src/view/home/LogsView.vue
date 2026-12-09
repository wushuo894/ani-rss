<template>
  <div class="logs-page app-page-layout">
    <PageHeaderView title="日志" :subtitle="`共 ${logs.length} 条 · 显示 ${filteredLogs.length} 条`">
      <template #actions>
        <div class="log-actions">
          <button
              type="button"
              class="live-toggle-btn"
              :class="{ 'is-active': autoRefresh }"
              :title="autoRefresh ? '关闭自动刷新（每 3 秒）' : '开启自动刷新（每 3 秒）'"
              @click="toggleAutoRefresh">
            <span class="live-dot"/>
            <span class="action-label">自动刷新</span>
          </button>
          <el-tooltip content="下载日志" placement="bottom">
            <el-button @click="downloadLogs" class="auto-button log-glass-btn" icon="Download">
              下载
            </el-button>
          </el-tooltip>
          <el-tooltip content="刷新日志" placement="bottom">
            <el-button :loading="getLogsLoading" @click="getLogs({ forceScroll: true })"
                       class="auto-button log-glass-btn" icon="Refresh">
              刷新
            </el-button>
          </el-tooltip>
          <el-button :loading="clearLoading"
                     class="auto-button"
                     type="danger"
                     plain
                     icon="Delete"
                     @click="confirmClearLogs">
            清空
          </el-button>
        </div>
      </template>
    </PageHeaderView>
    <div v-loading="loading" class="logs-body app-page-content app-page-padding">
      <section class="logs-toolbar" aria-label="日志筛选">
        <el-input
            v-model="searchText"
            :prefix-icon="Search"
            class="log-search"
            clearable
            placeholder="搜索日志内容、来源或线程…"/>
        <div class="level-pills" role="group" aria-label="日志等级筛选">
          <button
              v-for="level in levels"
              :key="level"
              type="button"
              class="level-pill"
              :class="[`is-${level.toLowerCase()}`, { 'is-active': selectLevels.includes(level), 'is-zero': !levelCounts[level] }]"
              @click="toggleLevel(level)">
            <span class="level-dot" :class="`is-${level.toLowerCase()}`"/>
            <span class="level-pill-name">{{ level }}</span>
            <span class="level-pill-count">{{ levelCounts[level] }}</span>
          </button>
        </div>
        <el-select
            v-model="selectLoggerNames"
            class="logger-select"
            clearable
            collapse-tags
            collapse-tags-tooltip
            filterable
            multiple
            placeholder="全部来源">
          <el-option
              v-for="loggerName in loggerNames"
              :key="loggerName"
              :label="loggerName.split('.').pop()"
              :value="loggerName"/>
        </el-select>
      </section>

      <div class="log-viewer">
        <div class="log-columns" aria-hidden="true">
          <span>时间</span>
          <span>级别</span>
          <span>来源</span>
          <span>内容</span>
        </div>
        <el-scrollbar ref="scrollbarRef" class="logs-scrollbar" always @scroll="handleScroll">
          <div ref="innerRef" class="log-list">
            <div v-if="!filteredLogs.length" class="logs-empty">
              <el-empty :description="logs.length ? '没有匹配的日志' : '暂无日志'" :image-size="68"/>
            </div>
            <div v-for="(entry, index) in filteredLogs"
                 v-else
                 :key="`${entry.timestamp}-${index}`"
                 class="log-entry"
                 :class="`level-${entry.level.toLowerCase()}`">
              <el-tooltip :content="entry.timestamp" placement="top">
                <time class="log-time">{{ entry.time }}</time>
              </el-tooltip>
              <span class="log-level">{{ entry.level }}</span>
              <el-tooltip :content="`${entry.loggerName}（点击筛选该来源）`" placement="top">
                <button
                    type="button"
                    class="log-source"
                    :class="{ 'is-filtered': selectLoggerNames.includes(entry.loggerName) }"
                    @click="toggleLoggerFilter(entry.loggerName)">
                  <span class="logger-name">{{ entry.shortLoggerName }}</span>
                  <span class="thread-name">{{ entry.threadName }}</span>
                </button>
              </el-tooltip>
              <pre class="log-message"><template v-for="(part, partIndex) in highlightMessage(entry.message)"
                                                 :key="partIndex"><mark v-if="part.match"
                                                                        class="log-highlight">{{ part.text }}</mark><template
                  v-else>{{ part.text }}</template></template></pre>
              <button
                  type="button"
                  class="log-copy-btn"
                  title="复制该条日志"
                  aria-label="复制该条日志"
                  @click.stop="copyLogEntry(entry)">
                <el-icon>
                  <CopyDocument/>
                </el-icon>
              </button>
            </div>
          </div>
        </el-scrollbar>
        <transition name="scroll-fab">
          <button
              v-if="showScrollBottom && filteredLogs.length"
              type="button"
              class="scroll-bottom-btn"
              title="回到底部"
              @click="scrollToBottom">
            <el-icon>
              <ArrowDown/>
            </el-icon>
            <span>回到底部</span>
          </button>
        </transition>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed, nextTick, onActivated, onDeactivated, onUnmounted, ref} from "vue";
import {ArrowDown, CopyDocument, Search} from "@element-plus/icons-vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {authorization} from "@/js/global.js";
import PageHeaderView from "@/view/custom/PageHeaderView.vue";
import * as http from "@/js/http.js";
import {formatTime} from "@/js/format.js";

const levels = ['DEBUG', 'INFO', 'WARN', 'ERROR']
const loading = ref(true)
const getLogsLoading = ref(false)
const clearLoading = ref(false)
const autoRefresh = ref(false)
const showScrollBottom = ref(false)
const logs = ref([])
const searchText = ref('')
const selectLevels = ref([...levels])
const selectLoggerNames = ref([])
const scrollbarRef = ref()
const innerRef = ref()

let pollTimer

const loggerNames = computed(() => Array.from(new Set(
    logs.value.map(item => item.loggerName).filter(Boolean)
)).sort())

const levelCounts = computed(() => Object.fromEntries(
    levels.map(level => [level, logs.value.filter(item => item.level === level).length])
))

const normalizedLogs = computed(() => logs.value.map(item => {
  const {loggerName, ts} = item
  const timestamp = formatTime(ts)
  return {
    ...item,
    timestamp,
    time: timestamp.slice(11),
    shortLoggerName: loggerName ? loggerName.split('.').pop() : ''
  }
}))

const filteredLogs = computed(() => {
  const keyword = searchText.value.trim().toLowerCase()
  return normalizedLogs.value.filter(item => {
    if (selectLevels.value.length && !selectLevels.value.includes(item.level)) {
      return false
    }
    if (selectLoggerNames.value.length && !selectLoggerNames.value.includes(item.loggerName)) {
      return false
    }
    if (!keyword) {
      return true
    }
    return [item.message, item.loggerName, item.threadName, item.level]
        .filter(Boolean)
        .some(value => value.toLowerCase().includes(keyword))
  })
})

const toggleLevel = level => {
  if (selectLevels.value.includes(level)) {
    selectLevels.value = selectLevels.value.filter(item => item !== level)
  } else {
    selectLevels.value = [...selectLevels.value, level]
  }
}

const toggleLoggerFilter = loggerName => {
  if (!loggerName) {
    return
  }
  if (selectLoggerNames.value.includes(loggerName)) {
    selectLoggerNames.value = selectLoggerNames.value.filter(item => item !== loggerName)
  } else {
    selectLoggerNames.value = [...selectLoggerNames.value, loggerName]
  }
}

const highlightMessage = message => {
  const text = String(message ?? '')
  const keyword = searchText.value.trim()
  if (!keyword) {
    return [{text, match: false}]
  }
  const escaped = keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const parts = text.split(new RegExp(`(${escaped})`, 'gi'))
  const lower = keyword.toLowerCase()
  return parts
      .filter(part => part.length > 0)
      .map(part => ({text: part, match: part.toLowerCase() === lower}))
}

const copyLogEntry = async entry => {
  const line = `${entry.timestamp} [${entry.level}] ${entry.loggerName} - ${entry.message}`
  try {
    await navigator.clipboard.writeText(line)
    ElMessage.success('已复制该条日志')
  } catch {
    ElMessage.error('复制失败，请手动选择文本')
  }
}

const isNearBottom = () => {
  const wrap = scrollbarRef.value?.wrapRef
  if (!wrap) {
    return true
  }
  return wrap.scrollHeight - wrap.scrollTop - wrap.clientHeight < 64
}

const handleScroll = () => {
  showScrollBottom.value = !isNearBottom()
}

const scrollToBottom = async () => {
  await nextTick()
  scrollbarRef.value?.setScrollTop(innerRef.value?.scrollHeight || 0)
  showScrollBottom.value = false
}

const getLogs = ({silent = false, forceScroll = false} = {}) => {
  const shouldScroll = forceScroll || !logs.value.length || isNearBottom()
  if (!silent) {
    getLogsLoading.value = true
  }
  if (!logs.value.length) {
    loading.value = true
  }
  return http.logs()
      .then(async res => {
        logs.value = res.data || []
        selectLoggerNames.value = selectLoggerNames.value
            .filter(loggerName => loggerNames.value.includes(loggerName))
        if (shouldScroll) {
          await scrollToBottom()
        }
      })
      .finally(() => {
        loading.value = false
        getLogsLoading.value = false
      })
}

const stopPolling = () => {
  clearInterval(pollTimer)
  pollTimer = undefined
}

const startPolling = () => {
  stopPolling()
  pollTimer = setInterval(() => {
    getLogs({silent: true})
  }, 3000)
}

const toggleAutoRefresh = () => {
  autoRefresh.value = !autoRefresh.value
  if (autoRefresh.value) {
    getLogs({silent: true})
    startPolling()
  } else {
    stopPolling()
  }
}

const clearLogs = () => {
  clearLoading.value = true
  http.clearLogs()
      .then(() => {
        selectLoggerNames.value = []
        return getLogs({forceScroll: true})
      })
      .finally(() => {
        clearLoading.value = false
      })
}

// 清理操作不可恢复，执行接口前通过模态弹窗进行二次确认。
const confirmClearLogs = () => {
  ElMessageBox.confirm(
      '清空后当前所有运行日志将被永久移除，无法恢复，是否继续？',
      '清空日志',
      {
        confirmButtonText: '确认清空',
        confirmButtonClass: 'el-button--danger',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: 'warning'
      }
  ).then(clearLogs).catch(() => {
  })
}

const downloadLogs = () => {
  window.open(`api/downloadLogs?s=${authorization.value}`)
}

onActivated(() => {
  getLogs({forceScroll: true})
  if (autoRefresh.value) {
    startPolling()
  }
})
onDeactivated(stopPolling)
onUnmounted(stopPolling)
</script>

<style scoped>
.logs-page {
  padding-bottom: 4px;
}

.logs-body {
  padding-bottom: 18px;
}

.log-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}

.log-actions .el-button {
  margin-left: 0;
}

.log-glass-btn {
  border-color: var(--app-border);
  background: var(--app-surface);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
}

.log-glass-btn:hover {
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.live-toggle-btn {
  height: 32px;
  padding: 0 12px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border-radius: var(--el-border-radius-base);
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  transition: border-color 0.18s ease, background-color 0.18s ease, color 0.18s ease;
}

.live-toggle-btn:hover {
  border-color: var(--app-border-hover);
  color: var(--el-text-color-primary);
}

.live-toggle-btn.is-active {
  color: #10b981;
  border-color: rgba(16, 185, 129, 0.35);
  background: rgba(16, 185, 129, 0.12);
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--el-text-color-placeholder);
  transition: background-color 0.18s ease, box-shadow 0.18s ease;
}

.live-toggle-btn.is-active .live-dot {
  background: #10b981;
  box-shadow: 0 0 8px rgba(16, 185, 129, 0.85);
}

.logs-toolbar {
  flex-shrink: 0;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  margin-bottom: 12px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  backdrop-filter: blur(16px) saturate(140%);
  -webkit-backdrop-filter: blur(16px) saturate(140%);
}

.log-search {
  flex: 1 1 200px;
  min-width: 160px;
}

.level-pills {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.level-pill {
  height: 32px;
  padding: 0 10px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-secondary);
  font-size: 11px;
  font-weight: 650;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, color 0.16s ease, opacity 0.16s ease;
}

.level-pill:not(.is-active) {
  opacity: 0.55;
}

.level-pill:hover {
  opacity: 1;
  border-color: var(--app-border-hover);
}

.level-pill.is-active.is-debug {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
  border-color: var(--app-border-hover);
}

.level-pill.is-active.is-info {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}

.level-pill.is-active.is-warn {
  color: var(--el-color-warning);
  background: rgba(245, 158, 11, 0.12);
  border-color: rgba(245, 158, 11, 0.3);
}

.level-pill.is-active.is-error {
  color: var(--el-color-danger);
  background: rgba(239, 68, 68, 0.12);
  border-color: rgba(239, 68, 68, 0.3);
}

.level-pill-count {
  font-variant-numeric: tabular-nums;
  opacity: 0.8;
}

.level-dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background-color: var(--el-text-color-secondary);
}

.level-dot.is-info {
  background-color: var(--el-color-primary);
}

.level-dot.is-warn {
  background-color: var(--el-color-warning);
}

.level-dot.is-error {
  background-color: var(--el-color-danger);
}

.logger-select {
  flex: 0 1 220px;
  min-width: 150px;
}

.log-viewer {
  position: relative;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
  backdrop-filter: blur(16px) saturate(140%);
  -webkit-backdrop-filter: blur(16px) saturate(140%);
}

.log-columns,
.log-entry {
  display: grid;
  grid-template-columns: 78px 58px minmax(136px, 210px) minmax(0, 1fr);
  column-gap: 10px;
}

.log-columns {
  flex-shrink: 0;
  padding: 10px 14px;
  background: var(--el-fill-color-lighter);
  border-bottom: 1px solid var(--app-border);
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-weight: 600;
}

.logs-scrollbar {
  flex: 1;
  min-height: 0;
}

.log-list {
  min-height: 100%;
}

.logs-empty {
  padding: 40px 16px;
}

.log-entry {
  position: relative;
  align-items: start;
  padding: 8px 38px 8px 11px;
  border-bottom: 1px solid var(--app-border);
  border-left: 3px solid transparent;
  transition: background-color 0.14s ease;
}

.log-entry:last-child {
  border-bottom: none;
}

.log-entry:hover {
  background-color: var(--el-fill-color-light);
}

.log-entry.level-info {
  border-left-color: color-mix(in srgb, var(--el-color-primary) 45%, transparent);
}

.log-entry.level-warn {
  border-left-color: var(--el-color-warning);
  background-color: rgba(245, 158, 11, 0.065);
}

.log-entry.level-warn:hover {
  background-color: rgba(245, 158, 11, 0.11);
}

.log-entry.level-error {
  border-left-color: var(--el-color-danger);
  background-color: rgba(239, 68, 68, 0.075);
}

.log-entry.level-error:hover {
  background-color: rgba(239, 68, 68, 0.12);
}

.log-time,
.log-level,
.logger-name,
.thread-name,
.log-message {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, "Liberation Mono", monospace;
}

.log-time {
  padding-top: 2px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.log-level {
  width: fit-content;
  min-width: 46px;
  height: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0 6px;
  border-radius: 6px;
  color: var(--el-text-color-secondary);
  background-color: var(--el-fill-color-light);
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

.level-info .log-level {
  color: var(--el-color-primary);
  background-color: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
}

.level-warn .log-level {
  color: var(--el-color-warning);
  background-color: rgba(245, 158, 11, 0.16);
}

.level-error .log-level {
  color: var(--el-color-danger);
  background-color: rgba(239, 68, 68, 0.16);
}

.log-source {
  min-width: 0;
  padding: 0;
  border: none;
  background: transparent;
  text-align: left;
  display: grid;
  gap: 2px;
  cursor: pointer;
}

.log-source:hover .logger-name,
.log-source.is-filtered .logger-name {
  color: var(--el-color-primary);
}

.logger-name,
.thread-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logger-name {
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  transition: color 0.14s ease;
}

.thread-name {
  color: var(--el-text-color-placeholder);
  font-size: 10px;
}

.log-message {
  min-width: 0;
  margin: 0;
  color: var(--el-text-color-primary);
  font-size: 12px;
  line-height: 1.55;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.log-highlight {
  padding: 0 2px;
  border-radius: 3px;
  background: rgba(250, 204, 21, 0.35);
  color: inherit;
}

.log-copy-btn {
  position: absolute;
  top: 7px;
  right: 8px;
  width: 24px;
  height: 24px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  border: 1px solid var(--app-border);
  background: var(--app-surface-strong);
  color: var(--el-text-color-secondary);
  font-size: 12px;
  cursor: pointer;
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.14s ease, color 0.14s ease, border-color 0.14s ease;
}

.log-entry:hover .log-copy-btn,
.log-copy-btn:focus-visible {
  opacity: 1;
  pointer-events: auto;
}

.log-copy-btn:hover {
  color: var(--el-color-primary);
  border-color: var(--app-border-hover);
}

.scroll-bottom-btn {
  position: absolute;
  right: 18px;
  bottom: 16px;
  z-index: 4;
  height: 32px;
  padding: 0 12px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border-radius: 999px;
  border: 1px solid var(--app-border-hover);
  background: var(--app-surface-strong);
  color: var(--el-text-color-primary);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: var(--app-shadow);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  transition: transform 0.18s ease, border-color 0.18s ease;
}

.scroll-bottom-btn:hover {
  transform: translateY(-1px);
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}

.scroll-fab-enter-active,
.scroll-fab-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.scroll-fab-enter-from,
.scroll-fab-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

@media (max-width: 1020px) {
  .logs-toolbar {
    flex-wrap: wrap;
  }

  .log-search {
    flex: 1 1 220px;
  }

  .level-pills {
    flex-wrap: wrap;
  }

  .logger-select {
    flex: 1 1 180px;
  }
}

@media (max-width: 700px) {
  .action-label {
    display: none;
  }

  .logs-toolbar {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
  }

  .log-search,
  .logger-select {
    width: 100%;
    min-width: 0;
  }

  .level-pills {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .level-pill {
    justify-content: center;
    padding: 0 4px;
  }

  .log-columns {
    display: none;
  }

  .log-entry {
    grid-template-columns: 70px 52px minmax(0, 1fr);
    padding-right: 12px;
    row-gap: 6px;
  }

  .log-message {
    grid-column: 1 / -1;
  }

  .thread-name {
    display: none;
  }
}
</style>
