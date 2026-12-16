<template>
  <DefineGroupList v-slot="{ items }">
    <div class="group-content">
      <el-skeleton :loading="groupLoading" animated>
        <template #template>
          <div class="group-skeleton-list">
            <div v-for="idx in 3" :key="idx" class="group-skeleton-row">
              <el-skeleton-item variant="rect" class="sk-checkbox"/>
              <div class="sk-main">
                <el-skeleton-item variant="text" class="sk-name"/>
                <el-skeleton-item variant="text" class="sk-date"/>
              </div>
              <div v-if="showTag()" class="sk-tags">
                <el-skeleton-item variant="rect" class="sk-tag"/>
                <el-skeleton-item variant="rect" class="sk-tag is-short"/>
              </div>
              <el-skeleton-item variant="button" class="sk-action"/>
            </div>
          </div>
        </template>
        <template #default>
          <el-collapse accordion>
            <el-collapse-item v-for="group in items" :key="group.rss">
              <template #title>
                <div class="group-title-wrapper">
                  <div class="group-checkbox-wrapper">
                    <el-checkbox
                        :value="JSON.stringify(group)"
                        class="checkbox-margin"
                        @click.stop
                        @change="batchGroupChange($event, group)"/>
                  </div>
                  <div class="group-label">
                    <span class="group-name" :title="group.name">{{ group.name }}</span>
                    <span v-if="groupUpdateText(group)" class="group-update-day">
                      {{ groupUpdateText(group) }}
                    </span>
                  </div>
                  <div v-if="showTag()" class="group-tags">
                    <span
                        v-for="tag in group.groupRegex?.tags || []"
                        :key="tag"
                        class="group-tag-pill">
                      {{ tag }}
                    </span>
                  </div>
                  <div class="group-action">
                    <el-button size="small" type="primary" plain icon="Plus" @click.stop="callback(group)">
                      添加
                    </el-button>
                  </div>
                </div>
              </template>
              <div class="group-items">
                <div v-for="ti in group.items" :key="ti.title" class="torrent-row-card">
                  <div class="torrent-row-title">{{ ti.title }}</div>
                  <div class="item-footer">
                    <span class="torrent-row-meta">
                      {{ ti.formatSize }} · {{ ti.publishedAt }}
                    </span>
                    <div class="torrent-row-actions">
                      <el-tooltip content="复制磁力链接" placement="top">
                        <el-button size="small" :icon="DocumentCopy" bg text @click="copy(ti.magnet)"/>
                      </el-tooltip>
                      <el-tooltip v-if="ti.torrent" content="下载种子" placement="top">
                        <el-button size="small" :icon="DownloadIcon" bg text @click="open(ti.torrent)"/>
                      </el-tooltip>
                    </div>
                  </div>
                </div>
              </div>
            </el-collapse-item>
          </el-collapse>
        </template>
      </el-skeleton>
    </div>
  </DefineGroupList>
  <BatchAdditionView
      ref="batchAdditionRef"
      v-model="batchAdditionDialogVisible"
      :items="batchAdditionItems"
      :type="sourceMeta.rssType"
      @done="batchDone"/>
  <el-dialog
      v-model="matchDialogVisible"
      append-to-body
      align-center
      center
      title="选择匹配规则"
      width="min(460px, calc(100vw - 32px))"
      @close="cancelBatchMatch">
    <div class="match-content">
      <el-radio-group v-model="addAni.match" class="match-radio-list">
        <div
            v-for="(regexItems, idx) in regexList"
            :key="idx"
            class="match-item"
            :class="{ 'is-selected': addAni.match === matchValue(regexItems) }"
            @click="addAni.match = matchValue(regexItems)">
          <el-radio class="match-radio" :value="matchValue(regexItems)">
            <div class="match-tags">
              <template v-if="regexItems.length">
                <span v-for="regexItem in regexItems" :key="regexItem.label" class="match-tag-pill">
                  {{ regexItem.label }}
                </span>
              </template>
              <span v-else class="match-tag-pill is-all">全部</span>
            </div>
          </el-radio>
        </div>
      </el-radio-group>
    </div>
    <div class="dialog-footer">
      <el-button bg text icon="Close" @click="matchDialogVisible = false">取消</el-button>
      <el-button icon="Check" type="primary" @click="confirmMatch">确定</el-button>
    </div>
  </el-dialog>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      width="min(860px, calc(100vw - 24px))"
      :title="sourceMeta.title">
    <el-checkbox-group v-model="rssList">
      <div class="content-wrapper">
        <div class="search-section">
          <div v-if="sourceMeta.searchable" class="search-header">
            <el-input
                v-model:model-value="text"
                clearable
                placeholder="请输入番剧标题搜索…"
                prefix-icon="Search"
                @clear="() => { text = ''; search() }"
                @keyup.enter="search"/>
            <el-button :loading="searchLoading" type="primary" plain icon="Search" @click="search">搜索</el-button>
            <el-select
                v-if="data.seasons.length"
                v-model="seasonSelect"
                class="season-select"
                :disabled="text.length > 0 || loading"
                @change="changeSeason">
              <el-option
                  v-for="season in data.seasons"
                  :key="season.value"
                  :label="season.label"
                  :value="season.value"/>
            </el-select>
            <el-button
                v-if="sourceMeta.alwaysShowBatch || data.seasons.length"
                :disabled="rssList.length < 1"
                type="primary"
                icon="Plus"
                @click="batchAddition">
              批量添加{{ rssList.length ? ` (${rssList.length})` : '' }}
            </el-button>
          </div>
          <div v-else class="ag-toolbar">
            <span class="ag-toolbar-hint">展开番剧并勾选字幕组，可一键批量添加</span>
            <el-button
                :disabled="rssList.length < 1"
                type="primary"
                icon="Plus"
                @click="batchAddition">
              批量添加{{ rssList.length ? ` (${rssList.length})` : '' }}
            </el-button>
          </div>
          <el-segmented
              v-model="viewMode"
              :options="VIEW_MODE_OPTIONS"
              class="view-mode-switch"
              @change="selectName = ''">
            <template #default="{ item }">
              <el-tooltip :content="item.label" placement="top" :show-after="300">
                <span class="view-mode-option" :aria-label="item.label">
                  <el-icon><component :is="item.icon"/></el-icon>
                </span>
              </el-tooltip>
            </template>
          </el-segmented>
        </div>
        <div class="scroll-container">
          <el-skeleton :loading="loading" animated class="catalog-skeleton">
            <template #template>
              <div class="catalog-skeleton-tabs">
                <el-skeleton-item v-for="idx in 7" :key="idx" variant="rect" class="sk-week-tab"/>
              </div>
              <RssSourcePosterGridView v-if="viewMode === 'grid'" loading class="catalog-skeleton-grid"/>
              <div v-else class="catalog-skeleton-list">
                <div v-for="idx in 7" :key="idx" class="catalog-skeleton-row">
                  <el-skeleton-item variant="image" class="sk-cover"/>
                  <el-skeleton-item variant="text" class="sk-anime-title"/>
                  <div class="sk-anime-badges">
                    <el-skeleton-item variant="rect" class="sk-pill"/>
                    <el-skeleton-item v-if="idx % 2 === 1" variant="rect" class="sk-pill is-status"/>
                  </div>
                </div>
              </div>
            </template>
            <template #default>
              <el-tabs v-model="activeName" class="week-tabs source-week-tabs">
                <el-tab-pane
                    v-for="week in data.weeks"
                    :key="week.weekLabel"
                    :label="week.weekLabel"
                    :name="week.weekLabel"
                    lazy>
                  <el-scrollbar class="week-pane-scrollbar">
                    <RssSourcePosterGridView
                        v-if="viewMode === 'grid'"
                        :items="week.items"
                        :selected="selectName"
                        v-slot="{ anime }"
                        @toggle="togglePoster">
                      <ReuseGroupList :items="groups[anime.id]"/>
                    </RssSourcePosterGridView>
                    <div v-else class="collapse-content">
                      <el-collapse accordion @change="collapseChange">
                        <el-collapse-item
                            v-for="anime in week.items"
                            :key="anime.id"
                            :name="anime.id"
                            class="source-anime-row">
                          <template #title>
                            <div class="collapse-title">
                              <img
                                  v-if="anime.cover"
                                  :src="proxyImage(anime.cover)"
                                  class="cover"
                                  loading="lazy"
                                  @click.stop="anime.url && open(anime.url)">
                              <span class="title-text" :title="anime.title">{{ anime.title }}</span>
                              <div class="anime-row-badges">
                                <span v-if="anime.score > 0" class="source-score-pill">
                                  <span>★</span>
                                  <span>{{ anime.score.toFixed(1) }}</span>
                                </span>
                                <span v-if="anime.exists" class="source-exists-pill">已订阅</span>
                              </div>
                            </div>
                          </template>
                          <ReuseGroupList v-if="selectName === anime.id" :items="groups[anime.id]"/>
                        </el-collapse-item>
                      </el-collapse>
                    </div>
                  </el-scrollbar>
                </el-tab-pane>
              </el-tabs>
            </template>
          </el-skeleton>
        </div>
      </div>
    </el-checkbox-group>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from "vue";
import {ElMessage} from "element-plus";
import {createReusableTemplate, useLocalStorage} from "@vueuse/core";
import {DocumentCopy, Download as DownloadIcon, Grid, List} from "@element-plus/icons-vue";
import {proxyImage} from "@/js/global.js";
import {fromNow} from "@/js/format.js";
import * as http from "@/js/http.js";
import BatchAdditionView from './BatchAdditionView.vue'
import RssSourcePosterGridView from './RssSourcePosterGridView.vue'

// 三个数据源的界面能力配置，统一驱动单个组件
const SOURCE_META = {
  mikan: {
    code: 'mikan',
    title: 'Mikan',
    rssType: 'mikan',
    searchable: true,
    minSearchLength: 2,
    alwaysShowBatch: false
  },
  anibt: {
    code: 'anibt',
    title: 'AniBT',
    rssType: 'ani-bt',
    searchable: true,
    minSearchLength: 0,
    alwaysShowBatch: true
  },
  ag: {
    code: 'ag',
    title: 'AnimeGarden',
    rssType: 'anime-garden',
    searchable: false,
    minSearchLength: 0,
    alwaysShowBatch: true
  }
}

// 回填模式由编辑订阅和备用 RSS 场景显式启用，默认保持新增订阅流程。
const props = defineProps({
  fillMode: {type: Boolean, default: false}
})

const currentSource = ref('mikan')
const sourceMeta = computed(() => SOURCE_META[currentSource.value] || SOURCE_META.mikan)

// 字幕组列表在列表与海报墙两种展示方式中共用
const [DefineGroupList, ReuseGroupList] = createReusableTemplate({
  props: {items: Array}
})

const VIEW_MODE_OPTIONS = [
  {value: 'list', label: '列表模式', icon: List},
  {value: 'grid', label: '海报墙模式', icon: Grid}
]
// 默认使用列表模式，用户切换后自动持久化到 localStorage
const viewMode = useLocalStorage('rss-source-view-mode', 'list')

// 批量添加订阅
const rssList = ref([])
const batchAdditionItems = ref([])

const groupLoading = ref(false)
const activeName = ref('')
const dialogVisible = ref(false)
const loading = ref(false)
const searchLoading = ref(false)
const data = ref({
  seasons: [],
  weeks: []
})

const text = ref('')
const seasonSelect = ref('')
const selectName = ref('')
const groups = ref({})

const normalizeSource = (source) => {
  const key = String(source || 'mikan').trim().toLowerCase()
  if (key === 'ani-bt' || key === 'ani_bt' || key === 'anibt') return 'anibt'
  if (key === 'anime-garden' || key === 'anime_garden' || key === 'animegarden' || key === 'ag') return 'ag'
  return 'mikan'
}

const extractMikanSearchText = (ani) => {
  if (!ani || typeof ani !== 'object') {
    return ''
  }
  if (ani.url) {
    try {
      const mikanId = new URL(ani.url).searchParams.get('bangumiId')
      if (mikanId) {
        return `id: ${mikanId}`
      }
    } catch {
      // 忽略非法 URL
    }
  }
  let title = ani.mikanTitle ? ani.mikanTitle : (ani.title || '')
  title = title.replace(/ ?\((19|20)\d{2}\)/g, '').trim()
  title = title.replace(/ ?\[tmdbid=(\d+)]/g, '').trim()
  return title.length > 2 ? title : ''
}

const show = (source = 'mikan', payload = '') => {
  currentSource.value = normalizeSource(source)
  dialogVisible.value = true
  seasonSelect.value = ''
  text.value = ''
  selectName.value = ''
  groups.value = {}
  data.value = {seasons: [], weeks: []}
  rssList.value = []
  batchMatchMap.value = {}

  let bgmUrl = ''
  if (currentSource.value === 'mikan') {
    text.value = extractMikanSearchText(payload)
  } else if (typeof payload === 'string') {
    bgmUrl = payload
  } else if (payload?.bgmUrl) {
    bgmUrl = payload.bgmUrl
  }

  fetchList({text: text.value, bgmUrl})
}

const search = () => {
  if (sourceMeta.value.minSearchLength > 0 && text.value.length > 0 && text.value.length < sourceMeta.value.minSearchLength) {
    ElMessage.error('搜索最少需要两个字符')
    return
  }
  searchLoading.value = true
  fetchList({text: text.value, season: seasonSelect.value}).finally(() => {
    searchLoading.value = false
  })
}

const fetchList = async ({text: keyword = '', season = '', bgmUrl = ''} = {}) => {
  loading.value = true
  return http.rssSourceList({
    source: currentSource.value,
    text: keyword,
    season,
    bgmUrl
  }).then(res => {
    const {seasons = [], weeks = [], totalItem = 0, currentSeason = ''} = res.data || {}
    if (totalItem < 1 || weeks.length < 1) {
      ElMessage.warning('搜索结果为空')
    }
    if (seasons.length) {
      data.value.seasons = seasons
    }
    data.value.weeks = weeks
    if (weeks.length) {
      activeName.value = weeks[0].weekLabel
    }
    if (currentSeason) {
      seasonSelect.value = currentSeason
    } else if (!seasonSelect.value && data.value.seasons.length) {
      const selected = data.value.seasons.find(item => item.selected)
      if (selected) {
        seasonSelect.value = selected.value
      }
    }
  }).finally(() => {
    loading.value = false
  })
}

const changeSeason = (value) => {
  if (!value) return
  fetchList({season: value})
}

const collapseChange = (id) => {
  if (!id) return
  selectName.value = id
  if (groups.value[id]) return
  groupLoading.value = true
  http.rssSourceGroups(currentSource.value, id)
      .then(res => {
        groups.value[id] = res.data || []
      })
      .finally(() => {
        groupLoading.value = false
      })
}

const togglePoster = (id) => {
  if (selectName.value === id) {
    selectName.value = ''
    return
  }
  collapseChange(id)
}

const groupUpdateText = (group) => {
  if (group.updateDay) return group.updateDay
  if (group.lastUpdatedAt) return fromNow(group.lastUpdatedAt, 'MM/DD/YYYY')
  return ''
}

const matchDialogVisible = ref(false)
const addAni = ref({
  bgmUrl: '',
  url: '',
  subgroup: '',
  match: ''
})

const regexList = ref([])
const batchMatchGroup = ref(null)
const batchMatchMap = ref({})
const selectedMatchGroup = ref(null)

const callback = (group) => {
  regexList.value = JSON.parse(JSON.stringify(group.groupRegex?.regexList || []))
  addAni.value.url = group.rss
  addAni.value.bgmUrl = group.bgmUrl || ''
  addAni.value.subgroup = group.name
  addAni.value.match = '[]'

  regexList.value.push([])
  selectedMatchGroup.value = group
  batchMatchGroup.value = null
  matchDialogVisible.value = true
}

// 批量勾选字幕组时先选择匹配规则，规则确认后随该字幕组一起提交。
const batchGroupChange = (checked, group) => {
  if (!checked) {
    delete batchMatchMap.value[group.rss]
    return
  }
  callback(group)
  batchMatchGroup.value = group
}

const confirmMatch = () => {
  if (batchMatchGroup.value) {
    batchMatchMap.value[batchMatchGroup.value.rss] = JSON.parse(addAni.value.match)
  } else if (props.fillMode) {
    // 编辑场景将选中的 RSS、字幕组和规则回填给父组件。
    emit('callback', addAni.value)
    dialogVisible.value = false
  } else {
    // 新增场景继续进入统一添加弹窗，保留正常的订阅确认流程。
    const source = {...selectedMatchGroup.value, match: JSON.parse(addAni.value.match)}
    batchAdditionItems.value = [JSON.stringify(source)]
    batchAdditionDialogVisible.value = true
    batchAdditionRef.value?.open(batchAdditionItems.value)
  }
  batchMatchGroup.value = null
  matchDialogVisible.value = false
}

const cancelBatchMatch = () => {
  if (!batchMatchGroup.value) return
  const value = JSON.stringify(batchMatchGroup.value)
  rssList.value = rssList.value.filter(item => item !== value)
  delete batchMatchMap.value[batchMatchGroup.value.rss]
  batchMatchGroup.value = null
}

const matchValue = (regexItems) => JSON.stringify(regexItems.map(it => it.regex))

const showTag = () => window.innerWidth > 900
const open = (url) => window.open(url)

defineExpose({show})
const emit = defineEmits(['callback'])

const batchAdditionDialogVisible = ref(false)
const batchAdditionRef = ref()

const batchAddition = async () => {
  batchAdditionItems.value = rssList.value.map(value => {
    const source = JSON.parse(value)
    source.match = batchMatchMap.value[source.rss] || []
    return JSON.stringify(source)
  })
  batchAdditionDialogVisible.value = true
  await batchAdditionRef.value?.open(batchAdditionItems.value)
}

const batchDone = () => {
  window.$reLoadList?.()
}

const copy = (v) => {
  const input = document.createElement('input')
  input.value = v
  document.body.appendChild(input)
  input.select()
  document.execCommand('copy')
  document.body.removeChild(input)
  ElMessage.success('已复制')
}
</script>

<style scoped>
.el-collapse {
  --el-collapse-header-height: 52px;
}

.match-radio-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
}

.match-item {
  width: 100%;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.match-item:hover {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.match-item.is-selected {
  border-color: color-mix(in srgb, var(--el-color-primary) 55%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 8%, var(--el-fill-color-lighter));
}

.match-radio {
  width: 100%;
  height: auto;
  margin-right: 0;
  padding: 10px 12px;
  align-items: center;
}

.match-radio :deep(.el-radio__label) {
  flex: 1;
  min-width: 0;
  padding-left: 10px;
}

.match-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
}

.match-tag-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
}

.match-tag-pill.is-all {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.dialog-footer {
  display: flex;
  width: 100%;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 12px;
  margin-top: 12px;
  border-top: 1px solid var(--app-border);
}

.dialog-footer :deep(.el-button + .el-button) {
  margin-left: 0;
}

.content-wrapper {
  min-height: 300px;
}

.search-section {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  margin-bottom: 12px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.search-header {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.view-mode-switch {
  flex-shrink: 0;
  height: 32px;
  padding: 2px;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  background: var(--el-bg-color);
  --el-segmented-bg-color: var(--el-bg-color);
  --el-segmented-item-selected-bg-color: color-mix(in srgb, var(--el-color-primary) 16%, transparent);
  --el-segmented-item-selected-color: var(--el-color-primary);
  --el-segmented-item-hover-bg-color: var(--el-fill-color-light);
  --el-segmented-item-active-bg-color: var(--el-fill-color);
  --el-border-radius-base: 6px;
}

.view-mode-switch :deep(.el-segmented__item) {
  padding: 0;
  min-height: 26px;
}

.view-mode-switch :deep(.el-segmented__item-selected) {
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--el-color-primary) 38%, transparent);
}

.view-mode-option {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 26px;
  font-size: 15px;
}

.search-header :deep(.el-input) {
  flex: 1 1 200px;
  min-width: 160px;
}

.search-header :deep(.el-button + .el-button) {
  margin-left: 0;
}

.ag-toolbar {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ag-toolbar-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.season-select {
  width: 124px;
  flex-shrink: 0;
}

.scroll-container {
  height: 560px;
}

.catalog-skeleton {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.catalog-skeleton-tabs {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px;
  margin-bottom: 10px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  overflow: hidden;
  flex-shrink: 0;
}

.sk-week-tab {
  width: 66px;
  height: 28px;
  border-radius: 7px;
  flex-shrink: 0;
}

.catalog-skeleton-list {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 2px 6px 8px 2px;
  overflow: hidden;
}

.catalog-skeleton-row {
  display: flex;
  align-items: center;
  gap: 14px;
  height: 92px;
  padding: 8px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  flex-shrink: 0;
}

.sk-cover {
  width: 56px;
  height: 76px;
  border-radius: 8px;
  flex-shrink: 0;
}

.sk-anime-title {
  flex: 1;
  max-width: 280px;
  height: 15px;
}

.sk-anime-badges {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.sk-pill {
  width: 48px;
  height: 22px;
  border-radius: 999px;
}

.sk-pill.is-status {
  width: 52px;
}

.catalog-skeleton-grid {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.source-week-tabs :deep(.el-tabs__header) {
  margin-bottom: 10px;
}

.source-week-tabs :deep(.el-tabs__nav-wrap::after),
.source-week-tabs :deep(.el-tabs__active-bar) {
  display: none;
}

.source-week-tabs :deep(.el-tabs__nav-wrap) {
  padding: 3px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.source-week-tabs :deep(.el-tabs__nav) {
  display: flex;
  gap: 4px;
}

.source-week-tabs :deep(.el-tabs__item) {
  height: 30px;
  padding: 0 12px !important;
  border-radius: 7px;
  border: 1px solid transparent;
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-regular);
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.source-week-tabs :deep(.el-tabs__item:hover) {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.source-week-tabs :deep(.el-tabs__item.is-active) {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.collapse-content {
  padding: 2px 6px 8px 2px;
}

.source-anime-row :deep(> .el-collapse-item__header) {
  height: 92px;
  padding: 8px 14px;
  margin-bottom: 8px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  overflow: hidden;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

/* Element Plus 2.x 的 collapse 标题容器默认未设置 min-width: 0，超长标题会撑破容器 */
.source-anime-row :deep(> .el-collapse-item__header > .el-collapse-item__title),
.group-content :deep(.el-collapse-item__title) {
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  overflow: hidden;
}

.source-anime-row :deep(> .el-collapse-item__header:hover) {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.source-anime-row :deep(> .el-collapse-item__wrap > .el-collapse-item__content) {
  margin-bottom: 8px;
  padding: 10px 12px;
}

.collapse-title {
  width: 100%;
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 14px;
  padding-right: 10px;
  overflow: hidden;
}

.cover {
  border-radius: 8px;
  border: 1px solid var(--app-border);
  cursor: pointer;
  width: 56px;
  height: 76px;
  object-fit: cover;
  flex-shrink: 0;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.16);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.cover:hover {
  transform: scale(1.05);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.24);
}

.title-text {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-align: left;
}

.anime-row-badges {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.source-score-pill {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.13);
  border: 1px solid rgba(251, 191, 36, 0.24);
}

.source-exists-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border: 1px solid rgba(52, 211, 153, 0.28);
}

.group-content {
  min-height: 50px;
}

.group-skeleton-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 4px 0;
}

.group-skeleton-row {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 50px;
  padding: 0 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.sk-checkbox {
  width: 16px;
  height: 16px;
  border-radius: 4px;
  flex-shrink: 0;
}

.sk-main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
}

.sk-name {
  width: 110px;
  height: 14px;
}

.sk-date {
  width: 68px;
  height: 12px;
}

.sk-tags {
  display: flex;
  align-items: center;
  gap: 6px;
}

.sk-tag {
  width: 52px;
  height: 20px;
  border-radius: 6px;
}

.sk-tag.is-short {
  width: 38px;
}

.sk-action {
  width: 58px;
  height: 24px;
  border-radius: 6px;
  flex-shrink: 0;
}

.group-title-wrapper {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.group-checkbox-wrapper {
  display: flex;
  align-items: center;
}

.checkbox-margin {
  margin-right: 4px;
}

.group-label {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  text-align: start;
}

.group-name {
  max-width: 150px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.group-update-day {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.group-tags {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.group-tag-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 550;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
}

.group-action {
  display: flex;
  align-items: center;
  margin-right: 10px;
}

.group-items {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.torrent-row-card {
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.torrent-row-title {
  font-size: 12px;
  font-weight: 550;
  line-height: 1.45;
  color: var(--el-text-color-primary);
  overflow-wrap: anywhere;
}

.item-footer {
  margin-top: 6px;
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.torrent-row-meta {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.torrent-row-actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.torrent-row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.match-content {
  width: 100%;
  margin-bottom: 4px;
}
</style>
