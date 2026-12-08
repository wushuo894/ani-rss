<template>
  <BatchAdditionView ref="batchAdditionRef" v-model="batchAdditionDialogVisible" :items="batchAdditionItems"
                     type="ani-bt"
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
        <div v-for="(regexItems, idx) in regexList" :key="idx" class="match-item">
          <el-radio :label="JSON.stringify(regexItems)"
                    :value="JSON.stringify(regexItems.map(it => it.regex))">
            <template v-if="regexItems.length">
              <span v-for="regexItem in regexItems" :key="regexItem.label" class="match-tag-pill">
                {{ regexItem.label }}
              </span>
            </template>
            <span v-else class="match-tag-pill is-all">全部</span>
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
      title="AniBT">
    <el-checkbox-group v-model="rssList">
      <div class="content-wrapper">
        <div class="search-section">
          <div class="search-header">
            <el-input v-model:model-value="title" clearable placeholder="请输入番剧标题搜索…"
                      prefix-icon="Search"
                      @clear="()=>{
                        title = ''
                        search()
                      }"
                      @keyup.enter="search()"/>
            <el-button :loading="searchLoading" type="primary" plain icon="Search" @click="search()">搜索</el-button>
            <el-select
                v-if="data.seasons.length"
                v-model="season"
                class="season-select"
                :disabled="title.length > 0 || loading"
                @change="change">
              <el-option v-for="itemSeason in data.seasons" :key="itemSeason"
                         :label="itemSeason" :value="itemSeason"/>
            </el-select>
            <el-button
                :disabled="rssList.length < 1"
                type="primary"
                icon="Plus"
                @click="batchAddition">
              批量添加{{ rssList.length ? ` (${rssList.length})` : '' }}
            </el-button>
          </div>
        </div>
        <div v-loading="loading" class="scroll-container">
          <el-tabs v-model="activeName" class="week-tabs source-week-tabs">
            <el-tab-pane v-for="item in data.items" :key="item.weekdayLabel"
                         :label="item.weekdayLabel" :name="item.weekdayLabel" lazy>
              <el-scrollbar class="week-pane-scrollbar">
                <div class="collapse-content">
                  <el-collapse accordion @change="collapseChange">
                    <el-collapse-item v-for="anime in item.animes" :key="anime['bgmId']" :name="anime['bgmId']" class="source-anime-row">
                      <template #title>
                        <div class="collapse-title">
                          <img :src="proxyImage(anime['cover'])" class="cover" v-if="anime.cover"
                               @click.stop="open(`https://anibt.net/anime/${anime['bgmId']}`)">
                          <span class="title-text" :title="anime.title.primary">{{ anime.title.primary }}</span>
                          <div class="anime-row-badges">
                            <span v-if="anime['rating'] > 0" class="source-score-pill">
                              <span>★</span>
                              <span>{{ anime['rating'].toFixed(1) }}</span>
                            </span>
                            <span v-if="anime['exists']" class="source-exists-pill">已订阅</span>
                          </div>
                        </div>
                      </template>
                      <div v-if="selectName === anime.bgmId" v-loading="groupLoading"
                           class="group-content">
                        <el-collapse accordion>
                          <el-collapse-item v-for="group in groups[anime.bgmId]" :key="group.rss">
                            <template #title>
                              <div class="group-title-wrapper">
                                <div class="group-checkbox-wrapper">
                                  <el-checkbox :value="JSON.stringify(group)" class="checkbox-margin" @click.stop
                                               @change="batchGroupChange($event, group)"/>
                                </div>
                                <div class="group-label">
                                  <span class="group-name" :title="group.name">{{ group.name }}</span>
                                  <span v-if="group['lastUpdatedAt']" class="group-update-day">
                                    {{ fromNow(group['lastUpdatedAt'], 'MM/DD/YYYY') }}
                                  </span>
                                </div>
                                <div v-if="showTag()" class="group-tags">
                                  <span v-for="tag in group['groupRegex']['tags']" :key="tag"
                                        class="group-tag-pill">
                                    {{ tag }}
                                  </span>
                                </div>
                                <div class="group-action">
                                  <el-button size="small" type="primary" plain @click.stop="callback(group)" icon="Plus">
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
                                    {{ ti['formatSize'] }} · {{ formatDate(ti['publishedAt']) }}
                                  </span>
                                  <div class="torrent-row-actions">
                                    <el-tooltip content="复制磁力链接" placement="top">
                                      <el-button size="small" :icon="DocumentCopy" bg text @click="copy(ti['magnet'])"/>
                                    </el-tooltip>
                                  </div>
                                </div>
                              </div>
                            </div>
                          </el-collapse-item>
                        </el-collapse>
                      </div>
                    </el-collapse-item>
                  </el-collapse>
                </div>
              </el-scrollbar>
            </el-tab-pane>
          </el-tabs>
        </div>
      </div>
    </el-checkbox-group>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {ElMessage, ElText} from "element-plus";
import {DocumentCopy} from "@element-plus/icons-vue";
import * as http from "@/js/http.js";
import BatchAdditionView from './BatchAdditionView.vue'
import {formatDate, fromNow} from "@/js/format.js";
import {proxyImage} from "@/js/global.js";

// 回填模式由编辑订阅和备用 RSS 场景显式启用，默认保持新增订阅流程。
const props = defineProps({
  fillMode: {type: Boolean, default: false}
})

// 批量添加订阅
let rssList = ref([]);
let batchAdditionItems = ref([])

let groupLoading = ref(false)
let activeName = ref("")
let dialogVisible = ref(false)
let loading = ref(false)
let data = ref({
  'seasons': [],
  'items': []
})

let season = ref('')

let show = (bgmUrl = '') => {
  dialogVisible.value = true
  data.value = {
    'seasons': [],
    'items': []
  }
  rssList.value = []
  batchMatchMap.value = {}
  search(bgmUrl)
}

let title = ref('')
let searchLoading = ref(false)

let search = async (bgmUrl = '') => {
  loading.value = true
  searchLoading.value = true
  return http.aniBT(season.value, bgmUrl, title.value)
      .then(res => {
        let {requestedSeason, availableSeasons, byWeekday} = res.data;

        season.value = requestedSeason
        data.value.seasons = availableSeasons
        data.value.items = byWeekday
        if (byWeekday.length) {
          activeName.value = byWeekday[0].weekdayLabel
        }
      })
      .finally(() => {
        loading.value = false
        searchLoading.value = false
      });
}

let change = (v) => {
  let body = data.value.seasons.filter(item => item === v)
  if (body.length) {
    search()
  }
}

let selectName = ref('')
let groups = ref({})

let collapseChange = (v) => {
  if (!v) {
    return
  }
  selectName.value = v
  if (groups.value[v]) {
    return;
  }
  groupLoading.value = true
  http.aniBTGroup(v)
      .then(res => {
        groups.value[v] = res.data
      })
      .finally(() => {
        groupLoading.value = false
      })
}


let matchDialogVisible = ref(false)

let addAni = ref({
  'bgmUrl': '',
  'url': '',
  'match': '',
  'group': ''
})

let regexList = ref([])
let batchMatchGroup = ref(null)
let batchMatchMap = ref({})
let selectedMatchGroup = ref(null)

let callback = v => {
  let {bgmId, rss, name} = v
  regexList.value = JSON.parse(JSON.stringify(v.groupRegex.regexList))

  addAni.value.bgmUrl = `https://bgm.tv/subject/${bgmId}`
  addAni.value.url = rss
  addAni.value.subgroup = name
  addAni.value.match = '[]'

  regexList.value.push([])
  selectedMatchGroup.value = v
  batchMatchGroup.value = null
  matchDialogVisible.value = true
}

// 批量勾选字幕组时先选择匹配规则，规则确认后随该字幕组一起提交。
let batchGroupChange = (checked, group) => {
  if (!checked) {
    delete batchMatchMap.value[group.rss]
    return
  }
  callback(group)
  batchMatchGroup.value = group
}

let confirmMatch = () => {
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

let cancelBatchMatch = () => {
  if (!batchMatchGroup.value) return
  const value = JSON.stringify(batchMatchGroup.value)
  rssList.value = rssList.value.filter(item => item !== value)
  delete batchMatchMap.value[batchMatchGroup.value.rss]
  batchMatchGroup.value = null
}

let showTag = () => {
  return window.innerWidth > 900;
}

let open = url => {
  window.open(url);
}

defineExpose({show})

let emit = defineEmits(['callback'])

let batchAdditionNum = ref(0)
let batchAdditionDialogVisible = ref(false)
let batchAdditionRef = ref()

let batchAddition = async () => {
  batchAdditionItems.value = rssList.value.map(value => {
    const source = JSON.parse(value)
    source.match = batchMatchMap.value[source.rss] || []
    return JSON.stringify(source)
  })
  batchAdditionDialogVisible.value = true
  await batchAdditionRef.value?.open(batchAdditionItems.value)
}
let batchDone = () => {
  window.$reLoadList?.()
}

let copy = (v) => {
  const input = document.createElement('input');
  input.value = v;
  document.body.appendChild(input);
  input.select();
  document.execCommand('copy');
  document.body.removeChild(input);
  ElMessage.success('已复制')
}

</script>

<style scoped>
.el-collapse {
  --el-collapse-header-height: 62px;
}

.match-radio-list {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}

.match-item {
  width: 100%;
  padding: 6px 10px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.match-tag-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  margin-right: 4px;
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
  padding: 10px 12px;
  margin-bottom: 12px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.search-header {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.search-header :deep(.el-input) {
  flex: 1 1 200px;
  min-width: 160px;
}

.search-header :deep(.el-button + .el-button) {
  margin-left: 0;
}

.season-select {
  width: 124px;
  flex-shrink: 0;
}

.scroll-container {
  height: 560px;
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
  padding: 0 12px;
  margin-bottom: 6px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: border-color 0.16s ease, background-color 0.16s ease;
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
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 12px;
  padding-right: 10px;
}

.cover {
  border-radius: 9px;
  border: 1px solid var(--app-border);
  cursor: pointer;
  width: 44px;
  height: 44px;
  object-fit: cover;
  flex-shrink: 0;
  transition: transform 0.18s ease;
}

.cover:hover {
  transform: scale(1.06);
}

.title-text {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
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

.match-content {
  width: 100%;
  margin-bottom: 4px;
}
</style>
