<template>
  <ImportAniView ref="importAniRef" @callback="getList"/>
  <DelAniView ref="delAniRef" @callback="reloadAllLists"/>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      class="manage-dialog"
      title="订阅管理"
      width="min(1040px, calc(100vw - 32px))">
    <div class="manage-content" v-loading="loading">
      <div class="manage-header">
        <div class="manage-toolbar">
          <div class="manage-search">
            <el-input
                v-model="text"
                clearable
                placeholder="搜索标题或拼音…"
                prefix-icon="Search"
            />
          </div>
          <div class="select-width">
            <el-select
                v-model="releaseDate"
                clearable
                placeholder="全部月份">
              <el-option v-for="it in releaseDateList"
                         :key="it" :label="it" :value="it"
              />
            </el-select>
          </div>
          <div class="manage-filter-pills" role="tablist" aria-label="状态筛选">
            <button
                v-for="filter in selectFilters"
                :key="filter.label"
                type="button"
                class="manage-filter-pill"
                :class="{ 'is-active': selectedFilter === filter.label }"
                @click="selectedFilter = filter.label">
              <span>{{ filter.label }}</span>
              <span class="manage-filter-count">{{ filterCount(filter) }}</span>
            </button>
          </div>
        </div>
        <div class="manage-header-actions">
          <span v-if="hasSelection" class="manage-selected-pill">
            已选 {{ selectedIds.length }} 项
          </span>
          <el-dropdown trigger="click">
            <el-button type="primary" plain icon="MoreFilled">
              批量操作
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item :disabled="!hasSelection" @click="updateTotalEpisodeNumber(false)">
                  <el-text>
                    <el-icon><RefreshRight/></el-icon>
                    更新总集数
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" @click="updateTotalEpisodeNumber(true)">
                  <el-text type="warning">
                    <el-icon><Refresh/></el-icon>
                    更新总集数 [F]
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" divided @click="batchScrape(false)">
                  <el-text>
                    <el-icon><RefreshRight/></el-icon>
                    刮削
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" @click="batchScrape(true)">
                  <el-text type="warning">
                    <el-icon><Refresh/></el-icon>
                    刮削 [F]
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" divided @click="batchEnable(true)">
                  <el-text type="primary">
                    <el-icon><CircleCheck/></el-icon>
                    启用
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" @click="batchEnable(false)">
                  <el-text type="warning">
                    <el-icon><CircleClose/></el-icon>
                    禁用
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item divided @click="importAniRef?.show">
                  <el-text>
                    <el-icon><Download/></el-icon>
                    导入
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" @click="exportData">
                  <el-text>
                    <el-icon><Upload/></el-icon>
                    导出
                  </el-text>
                </el-dropdown-item>
                <el-dropdown-item :disabled="!hasSelection" divided @click="showDeleteDialog">
                  <el-text type="danger">
                    <el-icon><Remove/></el-icon>
                    删除
                  </el-text>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <div class="manage-table-wrap">
        <el-table
            ref="tableRef"
            :data="searchList"
            height="460px"
            row-key="id"
            size="small"
            @selection-change="handleSelectionChange"
        >
          <el-table-column type="selection" width="46" fixed/>
          <el-table-column label="标题" min-width="220" fixed>
            <template #default="{row}">
              <span class="manage-title-cell" :title="row.title">
                {{ row.title }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="季" width="60" align="center">
            <template #default="{row}">
              <span class="manage-season-chip">S{{ row.season || 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="字幕组" width="118">
            <template #default="{row}">
              <span class="manage-subgroup-chip" :title="row.subgroup">{{ row.subgroup || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="88" align="center">
            <template #default="{row}">
              <span class="manage-status-pill" :class="{ 'is-enabled': row.enable }">
                <span class="manage-status-dot"/>
                {{ row.enable ? '已启用' : '未启用' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="进度" width="96" align="center">
            <template #default="{row}">
              <span class="manage-progress-pill" :class="{ 'is-complete': isCompleted(row) }">
                {{ row.currentEpisodeNumber }} / {{ row.totalEpisodeNumber || '*' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="68" align="center">
            <template #default="{row}">
              <span class="manage-type-pill" :class="{ 'is-ova': row.ova }">
                {{ row.ova ? 'OVA' : 'TV' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="URL" min-width="240" show-overflow-tooltip>
            <template #default="{row}">
              <code class="manage-url-cell">{{ row.url }}</code>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="manage-footer">
        <div class="manage-summary">
          <span>共 <strong>{{ searchList.length }}</strong> 项</span>
          <span v-if="list.length !== searchList.length" class="manage-summary-sub">
            （总计 {{ list.length }} 项）
          </span>
        </div>
        <el-button bg icon="Close" text @click="dialogVisible = false">关闭</el-button>
      </div>
    </div>
  </el-dialog>
</template>
<script setup>
import {computed, nextTick, ref, watch} from "vue";
import {ElMessage, ElText} from "element-plus";
import DelAniView from "./DelAniView.vue";
import ImportAniView from "@/view/home/ImportAniView.vue";
import {CircleCheck, CircleClose, Download, Refresh, RefreshRight, Remove, Upload} from "@element-plus/icons-vue";
import * as http from "@/js/http.js";

const selectFilters = [
  {
    label: '全部',
    predicate: () => true
  },
  {
    label: '已启用',
    predicate: item => item.enable
  },
  {
    label: '未启用',
    predicate: item => !item.enable
  }
]

const dialogVisible = ref(false)
const loading = ref(false)
const releaseDateList = ref([])
const releaseDate = ref('')
const selectedFilter = ref(selectFilters[0].label)
const selectedItems = ref([])
const list = ref([])
const text = ref('')
const delAniRef = ref()
const importAniRef = ref()
const tableRef = ref()

const activeFilter = computed(() =>
    selectFilters.find(filter => filter.label === selectedFilter.value) ?? selectFilters[0]
)
const normalizedSearchText = computed(() => text.value.trim().toLowerCase())
const baseFilteredList = computed(() => list.value.filter(item => {
  const query = normalizedSearchText.value
  if (query) {
    const matchesText = [item.title, item.pinyin, item.pinyinInitials]
        .some(value => String(value ?? '').toLowerCase().includes(query))
    if (!matchesText) {
      return false
    }
  }

  if (releaseDate.value && releaseDate.value !== String(item.releaseDate ?? '').replace(/-\d{2}$/, '')) {
    return false
  }

  return true
}))
const searchList = computed(() => baseFilteredList.value.filter(activeFilter.value.predicate))
const selectedIds = computed(() => selectedItems.value.map(item => item.id))
const hasSelection = computed(() => selectedIds.value.length > 0)

const filterCount = filter => baseFilteredList.value.filter(filter.predicate).length

const isCompleted = row => {
  const total = Number(row.totalEpisodeNumber)
  return Number.isFinite(total) && total > 0 && Number(row.currentEpisodeNumber) >= total
}

const clearSelection = () => {
  selectedItems.value = []
  tableRef.value?.clearSelection()
}

watch([text, releaseDate, selectedFilter], clearSelection)

const fetchList = async () => {
  const res = await http.listAni()
  const data = res.data ?? {}
  releaseDateList.value = data.releaseDateList ?? []
  list.value = (data.weekList ?? []).flatMap(week => week.items ?? [])
  await nextTick()
  clearSelection()
}

const getList = async () => {
  loading.value = true
  try {
    await fetchList()
  } finally {
    loading.value = false
  }
}

const reloadAllLists = async () => {
  await getList()
  window.$reLoadList?.()
}

const show = () => {
  releaseDate.value = ''
  selectedFilter.value = selectFilters[0].label
  text.value = ''
  clearSelection()
  dialogVisible.value = true
  getList()
}

const handleSelectionChange = value => {
  selectedItems.value = value
}

const requireSelection = () => {
  if (!hasSelection.value) {
    ElMessage.error('未选择订阅')
    return false
  }
  return true
}

const runSelectedAction = async (request, {reload = false} = {}) => {
  if (!requireSelection()) {
    return
  }

  loading.value = true
  try {
    const res = await request([...selectedIds.value])
    ElMessage.success(res.message)
    if (reload) {
      await fetchList()
      window.$reLoadList?.()
    }
  } finally {
    loading.value = false
  }
}

const exportData = () => {
  if (!requireSelection()) {
    return
  }

  const textContent = JSON.stringify(selectedItems.value)
  const blob = new Blob([textContent], {type: 'application/json'})
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a')
  anchor.style.display = 'none'
  anchor.href = url
  anchor.download = 'ani.v2.json'
  document.body.appendChild(anchor)
  try {
    anchor.click()
  } finally {
    document.body.removeChild(anchor)
    URL.revokeObjectURL(url)
  }
}

const showDeleteDialog = () => {
  if (requireSelection()) {
    delAniRef.value?.show(selectedItems.value)
  }
}

const batchEnable = value => {
  return runSelectedAction(ids => http.batchEnable(value, ids), {reload: true})
}

const updateTotalEpisodeNumber = force => {
  return runSelectedAction(ids => http.updateTotalEpisodeNumber(force, ids), {reload: true})
}

const batchScrape = force => {
  return runSelectedAction(ids => http.batchScrape(force, ids))
}

defineExpose({show})
</script>

<style scoped>
.manage-content {
  min-height: 360px;
}

.manage-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  margin-bottom: 12px;
  padding: 12px 14px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: var(--el-fill-color-lighter);
}

.manage-toolbar {
  min-width: 0;
  display: flex;
  align-items: center;
  flex: 1;
  flex-wrap: wrap;
  gap: 8px;
}

.manage-search {
  flex: 1 1 180px;
  min-width: 160px;
  max-width: 260px;
}

.select-width {
  width: 126px;
  flex-shrink: 0;
}

.manage-filter-pills {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.manage-filter-pill {
  height: 26px;
  padding: 0 10px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.manage-filter-pill:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.manage-filter-pill.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.manage-filter-count {
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  opacity: 0.78;
}

.manage-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.manage-selected-pill {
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

.manage-table-wrap :deep(.el-table) {
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 12px;
}

.manage-table-wrap :deep(.el-table .cell) {
  line-height: 1.5;
}

.manage-title-cell {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-primary);
}

.manage-season-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  padding: 0 6px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.manage-subgroup-chip {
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

.manage-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.manage-status-pill.is-enabled {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.manage-status-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
}

.manage-progress-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.13);
}

.manage-progress-pill.is-complete {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.manage-type-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  padding: 0 6px;
  border-radius: 6px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.03em;
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
}

.manage-type-pill.is-ova {
  color: #c084fc;
  background: rgba(192, 132, 252, 0.16);
}

.manage-url-cell {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.manage-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 14px;
  margin-top: 14px;
  border-top: 1px solid var(--app-border);
}

.manage-summary {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.manage-summary strong {
  color: var(--el-text-color-primary);
}

.manage-summary-sub {
  font-size: 12px;
  opacity: 0.78;
}

@media (max-width: 720px) {
  .manage-header {
    flex-direction: column;
    align-items: stretch;
  }

  .manage-search {
    max-width: none;
    width: 100%;
  }

  .select-width {
    flex: 1 1 120px;
  }

  .manage-filter-pills {
    width: 100%;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .manage-filter-pill {
    justify-content: center;
  }

  .manage-header-actions {
    justify-content: flex-end;
  }
}
</style>
