<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      center
      class="el-dialog-auto-width preview-dialog"
      title="下载预览"
      @closed="resetPreview">
    <div class="items-content" v-loading="loading">
      <div class="items-toolbar">
        <div class="items-toolbar-top">
          <div class="filter-pills" role="tablist" aria-label="下载状态筛选">
            <button
                v-for="filter in filters"
                :key="filter.label"
                type="button"
                class="filter-pill"
                :class="{ 'is-active': selectedFilter === filter.label }"
                @click="selectFilter(filter.label)">
              <span>{{ filter.label }}</span>
              <span class="filter-pill-count">{{ filterCount(filter) }}</span>
            </button>
          </div>
          <div class="items-button-container">
            <span v-if="selectedItems.length" class="selected-pill">
              已选 {{ selectedItems.length }} 项
            </span>
            <el-button
                size="small"
                :disabled="!selectedItems.length"
                icon="Check"
                type="primary"
                plain
                @click="allowDownload">
              允许下载
            </el-button>
            <el-button
                size="small"
                :disabled="!selectedItems.length"
                icon="Close"
                plain
                @click="forbidDownload">
              禁止下载
            </el-button>
            <PopconfirmView :title="deleteConfirmTitle" @confirm="deleteTorrentCache">
              <template #reference>
                <el-button
                    size="small"
                    :disabled="!selectedDownloadedItems.length"
                    :loading="deleteLoading"
                    icon="Remove"
                    type="danger"
                    plain>
                  删除种子
                </el-button>
              </template>
            </PopconfirmView>
          </div>
        </div>
        <div
            v-if="previewData.downloadPath"
            class="preview-path-bar"
            role="button"
            tabindex="0"
            title="点击复制保存路径"
            @click="copyTorrent(previewData.downloadPath)"
            @keydown.enter="copyTorrent(previewData.downloadPath)">
          <el-icon class="preview-path-icon"><FolderOpened/></el-icon>
          <span class="preview-path-label">保存位置</span>
          <code class="preview-path-value">{{ previewData.downloadPath }}</code>
          <el-icon class="preview-path-copy"><CopyDocument/></el-icon>
        </div>
      </div>

      <div class="items-table-container">
        <el-table
            ref="tableRef"
            :data="visibleItems"
            height="480"
            scrollbar-always-on
            size="small"
            class="preview-table"
            @selection-change="selectedItems = $event">
          <el-table-column type="selection" width="46" fixed/>
          <el-table-column label="下载" width="64" align="center">
            <template #default="{row}">
              <span class="status-chip" :class="notDownloadEpisodes.has(row.episode) ? 'is-muted' : 'is-success'">
                {{ notDownloadEpisodes.has(row.episode) ? '否' : '是' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="已下" width="64" align="center">
            <template #default="{row}">
              <span class="status-chip" :class="row.hasDownloaded ? 'is-primary' : 'is-muted'">
                {{ row.hasDownloaded ? '是' : '否' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="来源" width="68" align="center">
            <template #default="{row}">
              <span class="status-chip" :class="row.master ? 'is-accent' : 'is-muted'">
                {{ row.master ? '主RSS' : '备用' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="字幕组" min-width="108">
            <template #default="{row}">
              <span class="subgroup-chip" :title="row.subgroup">{{ row.subgroup || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="标题" min-width="340">
            <template #default="{row}">
              <span class="preview-title-cell">{{ row.title }}</span>
            </template>
          </el-table-column>
          <el-table-column label="重命名" min-width="260">
            <template #default="{row}">
              <span class="preview-rename-cell">{{ row.reName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="发布时间" width="150">
            <template #default="{row}">
              <span class="preview-mono-cell">{{ row.pubDate }}</span>
            </template>
          </el-table-column>
          <el-table-column label="InfoHash" width="170" show-overflow-tooltip>
            <template #default="{row}">
              <code class="preview-hash-cell">{{ row.infoHash }}</code>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="102" align="right">
            <template #default="{row}">
              <span class="preview-mono-cell">{{ row.formatSize }}</span>
            </template>
          </el-table-column>
          <el-table-column label="种子" width="136" align="center">
            <template #default="{row}">
              <div class="torrent-actions">
                <el-button bg size="small" text @click="copyTorrent(row.torrent)">复制</el-button>
                <el-button bg icon="FolderOpened" size="small" text @click="showTorrentPath(row.torrentPath)">
                  位置
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
        <el-alert
            v-if="omitAlertTitle"
            :closable="false"
            :title="omitAlertTitle"
            show-icon
            type="warning"/>
      </div>
    </div>
    <div class="flex items-footer">
      <div class="items-footer-meta">
        <span>共 <strong>{{ visibleItems.length }}</strong> 项</span>
        <span v-if="previewData.items.length !== visibleItems.length" class="items-footer-sub">
          （总计 {{ previewData.items.length }} 项）
        </span>
      </div>
      <el-button bg icon="Close" text @click="dialogVisible = false">关闭</el-button>
    </div>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {CopyDocument, FolderOpened} from "@element-plus/icons-vue";
import PopconfirmView from "@/view/custom/PopconfirmView.vue";
import * as http from "@/js/http.js";

const props = defineProps({
  ani: {
    type: Object,
    required: true
  }
})

const filters = [
  {
    label: '全部',
    predicate: () => true
  },
  {
    label: '已下载',
    predicate: item => item.hasDownloaded
  },
  {
    label: '未下载',
    predicate: item => !item.hasDownloaded
  }
]

const createEmptyPreview = () => ({
  downloadPath: '',
  items: [],
  omitList: []
})

const dialogVisible = ref(false)
const loading = ref(false)
const deleteLoading = ref(false)
const selectedFilter = ref(filters[0].label)
const selectedItems = ref([])
const previewData = ref(createEmptyPreview())
const tableRef = ref()
let loadVersion = 0

const activeFilter = computed(() =>
    filters.find(filter => filter.label === selectedFilter.value) ?? filters[0]
)
const visibleItems = computed(() => previewData.value.items.filter(activeFilter.value.predicate))
const selectedDownloadedItems = computed(() => selectedItems.value.filter(item => item.hasDownloaded))
const notDownloadEpisodes = computed(() => new Set(props.ani.notDownload ?? []))
const deleteConfirmTitle = computed(() => `删除${selectedDownloadedItems.value.length}个种子缓存?`)
const omitAlertTitle = computed(() => {
  const omitList = previewData.value.omitList
  return omitList.length ? `缺少集数: ${omitList.slice(0, 10).join('、')}` : ''
})

const filterCount = filter => previewData.value.items.filter(filter.predicate).length

const selectFilter = label => {
  if (selectedFilter.value === label) {
    return
  }
  selectedFilter.value = label
  clearSelection()
}

const fallbackCopy = value => {
  const input = document.createElement('input');
  input.value = value
  document.body.appendChild(input);
  input.select();
  const copied = document.execCommand('copy');
  document.body.removeChild(input);
  return copied
}

const copyTorrent = async value => {
  let copied = false
  try {
    if (!navigator.clipboard?.writeText) {
      throw new Error('Clipboard API is unavailable')
    }
    await navigator.clipboard.writeText(value)
    copied = true
  } catch {
    copied = fallbackCopy(value)
  }

  if (copied) {
    ElMessage.success('已复制')
  } else {
    ElMessage.error('复制失败')
  }
}

// 通过弹窗展示当前种子文件的完整路径，避免长路径挤占表格列宽。
const showTorrentPath = path => {
  ElMessageBox.alert(path || '暂无种子文件', '种子位置', {
    confirmButtonText: '关闭',
    center: true
  })
}

const clearSelection = () => {
  selectedItems.value = []
  tableRef.value?.clearSelection()
}

const resetPreview = () => {
  loadVersion++
  selectedFilter.value = filters[0].label
  previewData.value = createEmptyPreview()
  loading.value = false
  deleteLoading.value = false
  clearSelection()
}

const loadPreview = async () => {
  const currentVersion = ++loadVersion
  loading.value = true
  clearSelection()
  try {
    const res = await http.previewAni(props.ani)
    if (currentVersion !== loadVersion) {
      return
    }
    const data = res.data ?? {}
    previewData.value = {
      ...createEmptyPreview(),
      ...data,
      items: data.items ?? [],
      omitList: data.omitList ?? []
    }
  } finally {
    if (currentVersion === loadVersion) {
      loading.value = false
    }
  }
}

const show = () => {
  resetPreview()
  dialogVisible.value = true
  loadPreview()
}

const deleteTorrentCache = async () => {
  const infoHash = selectedDownloadedItems.value
      .map(item => item.infoHash)
      .filter(Boolean)
      .join(',')
  if (!infoHash) {
    return
  }

  deleteLoading.value = true
  try {
    const res = await http.deleteTorrent(props.ani.id, infoHash)
    ElMessage.success(res.message)
    if (dialogVisible.value) {
      await loadPreview()
    }
  } finally {
    deleteLoading.value = false
  }
}

const forbidDownload = () => {
  const episodes = new Set(props.ani.notDownload ?? [])
  selectedItems.value.forEach(item => episodes.add(item.episode))
  props.ani.notDownload = Array.from(episodes)
}

const allowDownload = () => {
  const selectedEpisodes = new Set(selectedItems.value.map(item => item.episode))
  props.ani.notDownload = (props.ani.notDownload ?? [])
      .filter(episode => !selectedEpisodes.has(episode))
}

defineExpose({show})
</script>

<style scoped>
.items-content {
  width: 100%;
  min-height: 360px;
}

.items-toolbar {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px 14px;
  margin-bottom: 12px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: var(--el-fill-color-lighter);
}

.items-toolbar-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

.filter-pills {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.filter-pill {
  height: 28px;
  padding: 0 11px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.filter-pill:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.filter-pill.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.filter-pill-count {
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  opacity: 0.78;
}

.items-button-container {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.items-button-container :deep(.el-button + .el-button) {
  margin-left: 0;
}

.selected-pill {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 24%, transparent);
}

.preview-path-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 7px 11px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.preview-path-bar:hover {
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.preview-path-icon {
  flex-shrink: 0;
  color: var(--el-color-primary);
  font-size: 14px;
}

.preview-path-label {
  flex-shrink: 0;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.preview-path-value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  color: var(--el-text-color-regular);
}

.preview-path-copy {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  opacity: 0.7;
}

.preview-path-bar:hover .preview-path-copy {
  opacity: 1;
  color: var(--el-color-primary);
}

.items-table-container {
  padding: 0;
}

.items-table-container :deep(.el-table) {
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 12px;
}

.items-table-container :deep(.el-alert) {
  margin-top: 10px;
  border-radius: 10px;
}

.status-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
  white-space: nowrap;
}

.status-chip.is-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.status-chip.is-primary {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.status-chip.is-accent {
  color: #a78bfa;
  background: rgba(167, 139, 250, 0.15);
}

.status-chip.is-muted {
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.subgroup-chip {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding: 2px 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.preview-title-cell {
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-primary);
}

.preview-rename-cell {
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}

.preview-mono-cell {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.preview-hash-cell {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.torrent-actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.torrent-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.items-footer {
  padding-top: 14px;
  margin-top: 14px;
  border-top: 1px solid var(--app-border);
  justify-content: space-between;
  align-items: center;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.items-footer-meta {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-variant-numeric: tabular-nums;
}

.items-footer-meta strong {
  color: var(--el-text-color-primary);
}

.items-footer-sub {
  font-size: 12px;
  opacity: 0.78;
}

@media (max-width: 700px) {
  :deep(.preview-dialog) {
    width: calc(100% - 24px) !important;
  }

  .items-toolbar-top {
    align-items: stretch;
    flex-direction: column;
  }

  .filter-pills {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .filter-pill {
    justify-content: center;
  }

  .items-button-container {
    justify-content: stretch;
  }

  .items-button-container :deep(.el-button) {
    flex: 1;
  }
}
</style>
