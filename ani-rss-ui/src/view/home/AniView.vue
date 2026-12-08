<template>
  <PreviewView ref="previewRef" :ani="props.ani"/>
  <AniBTView ref="aniBTRef" fill-mode @callback="mikanCallback"/>
  <MikanView ref="mikanRef" fill-mode @callback="mikanCallback"/>
  <AnimeGardenView ref="animeGardenRef" fill-mode @callback="mikanCallback"/>
  <TmdbGroupView ref="tmdbGroupRef" :ani="props.ani"/>
  <el-dialog
      v-model="tmdbSearchVisible"
      append-to-body
      align-center
      center
      title="指定 TMDB 条目"
      width="min(420px, calc(100vw - 32px))">
    <div class="tmdb-search-dialog">
      <div class="tmdb-search-meta">
        <span class="tmdb-type-pill">{{ props.ani.ova ? '电影 (Movie)' : '剧集 (TV)' }}</span>
        <span v-if="props.ani?.tmdb?.id" class="tmdb-current-id">当前 #{{ props.ani.tmdb.id }}</span>
      </div>
      <div class="tmdb-search-field">
        <label class="tmdb-search-label">TMDB ID 或链接</label>
        <el-input
            v-model.trim="tmdbIdInput"
            class="tmdb-id-input"
            clearable
            placeholder="例如 242143，或粘贴 themoviedb.org 链接"
            @keyup.enter="submitTmdbSearch"/>
        <div class="tmdb-search-hint">支持直接粘贴 TMDB 详情页网址，将自动提取数字 ID</div>
      </div>
    </div>
    <template #footer>
      <div class="tmdb-search-footer">
        <el-button bg text @click="tmdbSearchVisible = false">取消</el-button>
        <el-button
            type="primary"
            icon="Search"
            :disabled="!parsedTmdbId"
            :loading="tmdbSearchLoading"
            @click="submitTmdbSearch">
          匹配并应用
        </el-button>
      </div>
    </template>
  </el-dialog>
  <div class="ani-editor">
    <el-tabs v-model="activeName" class="ani-tabs tabs-center">
      <el-tab-pane label="基本" name="base" :lazy="true">
        <el-scrollbar max-height="62vh" ref="scrollbarRef" class="ani-scrollbar">
          <div class="ani-sections">
            <section class="ani-section">
              <div class="ani-section-title">元数据与标题</div>
              <el-form @submit.prevent label-width="68px" label-position="left" class="ani-form">
                <el-form-item label="标题">
                  <div class="full-width">
                    <el-input v-model.trim="props.ani.title" class="full-width"/>
                    <div class="change-title-button">
                      <el-button
                          size="small"
                          :loading="getBgmNameLoading"
                          bg
                          icon="DocumentAdd"
                          text
                          @click="getBgmName">
                        使用 Bangumi
                      </el-button>
                      <el-button
                          size="small"
                          @click="props.ani.title = ani.themoviedbName"
                          icon="DocumentAdd"
                          :disabled="props.ani.title === ani.themoviedbName || !ani.themoviedbName.length"
                          bg
                          text>
                        使用 TMDB
                      </el-button>
                    </div>
                  </div>
                </el-form-item>
                <el-form-item label="TMDB">
                  <div class="tmdb-group is-tmdb-row">
                    <div class="tmdb-display-box">
                      <span v-if="props.ani?.tmdb?.id" class="tmdb-id-badge">#{{ props.ani.tmdb.id }}</span>
                      <span v-else class="tmdb-id-badge is-empty">未匹配</span>
                      <a
                          v-if="props.ani?.tmdb?.id"
                          class="tmdb-title-link"
                          :href="`https://www.themoviedb.org/${props.ani.ova ? 'movie' : 'tv'}/${props.ani.tmdb.id}`"
                          :title="props.ani.themoviedbName"
                          target="_blank"
                          rel="noopener noreferrer">
                        {{ props.ani.themoviedbName || `TMDB #${props.ani.tmdb.id}` }}
                      </a>
                      <span v-else class="tmdb-title-empty" :title="props.ani.themoviedbName">
                        {{ props.ani.themoviedbName || '暂未关联 TMDB 条目' }}
                      </span>
                    </div>
                    <div class="tmdb-actions">
                      <el-tooltip content="按 TMDB ID 指定条目" placement="top">
                        <el-button
                            class="tmdb-action-btn"
                            icon="Search"
                            bg
                            text
                            @click="searchThemoviedb">
                          指定 ID
                        </el-button>
                      </el-tooltip>
                      <el-tooltip content="重新自动匹配 TMDB" placement="top">
                        <el-button
                            class="tmdb-icon-btn"
                            icon="Refresh"
                            bg
                            text
                            :loading="getThemoviedbNameLoading"
                            @click="getThemoviedbName"/>
                      </el-tooltip>
                    </div>
                  </div>
                </el-form-item>
                <el-form-item v-if="!props.ani.ova && props.ani.tmdb" label="剧集组">
                  <div class="tmdb-group">
                    <el-input v-model="props.ani.tmdb['tmdbGroupId']" placeholder="留空不使用剧集组"/>
                    <el-button bg text icon="Menu" title="选择剧集组" @click="tmdbGroupRef?.show"/>
                  </div>
                </el-form-item>
                <el-form-item label="BgmUrl" class="is-last-item">
                  <div class="tmdb-group">
                    <el-input v-model.trim="props.ani.bgmUrl" placeholder="https://bgm.tv/subject/12345"/>
                    <el-button bg text icon="link" title="打开 Bangumi 页面" @click="openUrl(props.ani.bgmUrl)"/>
                  </div>
                </el-form-item>
              </el-form>
            </section>

            <section class="ani-section">
              <div class="ani-section-header">
                <span class="ani-section-title">订阅源与集数</span>
                <div class="rss-source-btns">
                  <el-tooltip content="从 Mikan 选择" placement="top">
                    <el-button size="small" bg text @click="mikanRef?.show(props.ani)">
                      <template #icon>
                        <img src="@/icon/icon-Mikan.png" alt="mikan" class="icon"/>
                      </template>
                    </el-button>
                  </el-tooltip>
                  <el-tooltip content="从 AniBT 选择" placement="top">
                    <el-button size="small" bg text @click="aniBTShow">
                      <template #icon>
                        <img src="@/icon/icon-AniBT.png" alt="ani-bt" class="icon"/>
                      </template>
                    </el-button>
                  </el-tooltip>
                  <el-tooltip content="从 AnimeGarden 选择" placement="top">
                    <el-button size="small" bg text @click="animeGardenShow">
                      <template #icon>
                        <img src="@/icon/icon-AnimeGarden.png" alt="anime-garden" class="icon"/>
                      </template>
                    </el-button>
                  </el-tooltip>
                </div>
              </div>
              <el-form @submit.prevent label-width="68px" label-position="left" class="ani-form">
                <el-form-item label="主 RSS">
                  <div class="rss-input-row">
                    <el-input v-model:model-value="props.ani.subgroup" class="rss-subgroup-input" placeholder="字幕组"/>
                    <el-input v-model:model-value="props.ani.url" class="rss-url-input" placeholder="https://xxx.xxx"/>
                  </div>
                </el-form-item>
              </el-form>
              <div class="ani-meta-grid">
                <div class="ani-meta-field">
                  <label>开播日期</label>
                  <el-date-picker
                      class="full-width"
                      v-model="props.ani.releaseDate"
                      format="YYYY-MM-DD"
                      value-format="YYYY-MM-DD"
                  />
                </div>
                <div class="ani-meta-field">
                  <label>季</label>
                  <el-input-number
                      class="full-width"
                      :min="0"
                      v-model="props.ani.season"
                      :disabled="props.ani.ova"/>
                </div>
                <div class="ani-meta-field">
                  <label>集数偏移</label>
                  <el-input-number
                      class="full-width"
                      v-model:model-value="props.ani.offset"
                      :disabled="props.ani.ova"/>
                </div>
                <div class="ani-meta-field">
                  <label>总集数</label>
                  <el-input-number
                      class="full-width"
                      v-model:model-value="props.ani.totalEpisodeNumber"/>
                </div>
              </div>
            </section>

            <section class="ani-section">
              <div class="ani-section-title">过滤规则与状态</div>
              <el-form @submit.prevent label-width="68px" label-position="left" class="ani-form">
                <el-form-item label="匹配">
                  <ExcludeView v-model:exclude="props.ani.match" :import-exclude="false"/>
                </el-form-item>
                <el-form-item label="排除">
                  <ExcludeView v-model:exclude="props.ani.exclude" :import-exclude="true"/>
                </el-form-item>
              </el-form>
              <div class="ani-switch-row">
                <div class="ani-switch-card" :class="{ 'is-on': props.ani.enable }">
                  <span>启用订阅</span>
                  <el-switch v-model:model-value="props.ani.enable"/>
                </div>
                <div class="ani-switch-card" :class="{ 'is-on': props.ani['globalExclude'] }">
                  <span>全局排除</span>
                  <el-switch v-model:model-value="props.ani['globalExclude']"/>
                </div>
                <div class="ani-switch-card" :class="{ 'is-on': props.ani.ova }">
                  <span>剧场版</span>
                  <el-switch v-model:model-value="props.ani.ova"/>
                </div>
              </div>
            </section>
          </div>
        </el-scrollbar>
      </el-tab-pane>

      <el-tab-pane name="standby-rss" :lazy="true">
        <template #label>
          <span class="ani-tab-label">
            <span>备用 RSS</span>
            <span v-if="(props.ani.standbyRssList || []).length" class="ani-tab-count">
              {{ props.ani.standbyRssList.length }}
            </span>
          </span>
        </template>
        <StandbyRssView ref="standbyRssRef" :ani="props.ani"/>
      </el-tab-pane>

      <el-tab-pane label="自定义" name="custom" :lazy="true">
        <el-scrollbar max-height="62vh" class="ani-scrollbar">
          <div class="ani-sections">
            <section class="ani-section">
              <div class="ani-section-title">自定义规则与路径</div>
              <el-form @submit.prevent label-width="108px" label-position="left" class="ani-form">
                <el-form-item label="自定义集数规则">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model:model-value="props.ani.customEpisode"/>
                    <div class="flex full-width custom-inline-row">
                      <el-input class="full-width"
                                :disabled="!props.ani.customEpisode"
                                v-model:model-value="props.ani.customEpisodeStr"/>
                      <el-input-number v-model:model-value="props.ani.customEpisodeGroupIndex"
                                       :disabled="!props.ani.customEpisode"/>
                    </div>
                  </div>
                </el-form-item>
                <el-form-item label="自定义路径">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model:model-value="props.ani.customDownloadPath"/>
                    <el-input type="textarea" resize="none" class="full-width" :disabled="!props.ani.customDownloadPath"
                              :autosize="{ minRows: 2, maxRows: 4 }"
                              v-model:model-value="props.ani.customDownloadPathTemplate"/>
                    <div class="custom-path-footer">
                      <el-button size="small" :disabled="!props.ani.customDownloadPath" :loading="downloadPathLoading" bg icon="Refresh"
                                 text @click="downloadPath">
                        生成默认路径
                      </el-button>
                      <el-text size="small" type="info">
                        最终下载位置以 <strong>预览</strong> 为准
                      </el-text>
                    </div>
                  </div>
                </el-form-item>
                <el-form-item label="自定义上传">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model="props.ani.customUploadEnable"/>
                    <el-input
                        v-model="props.ani.customUploadPathTarget"
                        resize="none"
                        :autosize="{ minRows: 2, maxRows: 4 }"
                        :disabled="!props.ani.customUploadEnable"
                        class="full-width"
                        type="textarea"/>
                  </div>
                </el-form-item>
                <el-form-item label="自定义完结迁移">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model="props.ani.customCompleted"/>
                    <el-input type="textarea" resize="none" class="full-width" :disabled="!props.ani.customCompleted"
                              :autosize="{ minRows: 2, maxRows: 4 }"
                              v-model:model-value="props.ani.customCompletedPathTemplate"/>
                  </div>
                </el-form-item>
                <el-form-item label="重命名模版" class="is-last-item">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model="props.ani['customRenameTemplateEnable']"/>
                    <el-input v-model:model-value="props.ani['customRenameTemplate']"
                              :disabled="!props.ani['customRenameTemplateEnable']"
                              placeholder="${title} S${seasonFormat}E${episodeFormat}"/>
                    <el-link
                        class="custom-help-link"
                        type="primary"
                        href="https://docs.wushuo.top/config/basic/rename#rename-template"
                        target="_blank">
                      查看重命名模版说明 →
                    </el-link>
                  </div>
                </el-form-item>
              </el-form>
            </section>

            <section class="ani-section">
              <div class="ani-section-title">标签、优先保留与行为</div>
              <el-form @submit.prevent label-width="108px" label-position="left" class="ani-form">
                <el-form-item label="自定义标签">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model="props.ani.customTagsEnable"/>
                    <DisableView v-model="props.ani.customTagsEnable">
                      <CustomTagsView :config="props.ani"/>
                    </DisableView>
                  </div>
                </el-form-item>
                <el-form-item label="优先保留">
                  <div class="custom-field-stack full-width">
                    <el-switch v-model="props.ani.customPriorityKeywordsEnable"/>
                    <DisableView v-model="props.ani.customPriorityKeywordsEnable">
                      <PrioKeysView
                          v-model:keywords="props.ani.customPriorityKeywords"
                          :import-global="true"
                          :show-text="true"
                      />
                    </DisableView>
                  </div>
                </el-form-item>
                <el-form-item label="其它选项" class="is-last-item">
                  <div class="ani-policy-grid">
                    <label class="ani-policy-chip" :class="{ 'is-checked': props.ani.omit }">
                      <el-checkbox v-model="props.ani.omit" label="遗漏检测"/>
                    </label>
                    <label class="ani-policy-chip" :class="{ 'is-checked': props.ani.upload }">
                      <el-checkbox v-model="props.ani.upload" label="自动上传"/>
                    </label>
                    <label class="ani-policy-chip" :class="{ 'is-checked': props.ani.downloadNew }">
                      <el-checkbox v-model="props.ani.downloadNew" label="只下载最新集"/>
                    </label>
                    <label class="ani-policy-chip" :class="{ 'is-checked': props.ani['procrastinating'] }">
                      <el-checkbox v-model="props.ani['procrastinating']" label="摸鱼检测"/>
                    </label>
                    <label class="ani-policy-chip" :class="{ 'is-checked': props.ani['message'] }">
                      <el-checkbox v-model="props.ani['message']" label="通知"/>
                    </label>
                    <label class="ani-policy-chip" :class="{ 'is-checked': props.ani['completed'] }">
                      <el-checkbox v-model="props.ani['completed']" label="完结迁移"/>
                    </label>
                  </div>
                </el-form-item>
              </el-form>
            </section>
          </div>
        </el-scrollbar>
      </el-tab-pane>
    </el-tabs>
  </div>
  <div class="ani-footer">
    <div>
      <el-dropdown v-if="props.editMode" trigger="click">
        <el-button bg text icon="MoreFilled">
          其他
        </el-button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="refreshAni">
              <el-text>
                <el-icon><RefreshRight/></el-icon>
                刷新
              </el-text>
            </el-dropdown-item>
            <el-dropdown-item @click="scrape(false)">
              <el-text>
                <el-icon><RefreshRight/></el-icon>
                刮削
              </el-text>
            </el-dropdown-item>
            <el-dropdown-item @click="scrape(true)">
              <el-text type="warning">
                <el-icon><Refresh/></el-icon>
                刮削 [F]
              </el-text>
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
    <div class="ani-footer-right">
      <el-button @click="previewRef.show()" bg text icon="Grid">预览</el-button>
      <el-button icon="Check" type="primary" :loading="okLoading" @click="async ()=>{
        standbyRssRef?.normalize()
        okLoading = true
        emit('callback',()=>okLoading = false)
      }">确定
      </el-button>
    </div>
  </div>
</template>

<script setup>
import ExcludeView from "@/view/config/ExcludeView.vue";
import PrioKeysView from "@/view/config/PrioKeysView.vue";
import PreviewView from "./PreviewView.vue";
import {computed, onMounted, ref} from "vue";
import {ElMessage, ElMessageBox, ElText} from "element-plus";
import StandbyRssView from "./StandbyRssView.vue";
import MikanView from "./MikanView.vue";
import TmdbGroupView from "./TmdbGroupView.vue";
import CustomTagsView from "@/view/config/CustomTagsView.vue";
import {Refresh, RefreshRight} from "@element-plus/icons-vue";
import * as http from "@/js/http.js";
import {getBgmTitle} from "@/js/http.js";
import AniBTView from "@/view/home/AniBTView.vue";
import AnimeGardenView from "@/view/home/AnimeGardenView.vue";
import DisableView from "@/view/custom/DisableView.vue";

const activeName = ref('base')

const aniBTRef = ref()
const mikanRef = ref()
const animeGardenRef = ref()
const tmdbGroupRef = ref()
const standbyRssRef = ref()

const previewRef = ref()
const okLoading = ref(false)
const getThemoviedbNameLoading = ref(false)

const getThemoviedbName = () => {
  if (!props.ani.title.length) {
    return
  }

  getThemoviedbNameLoading.value = true
  http.getThemoviedbName({
    title: props.ani.title,
    ova: props.ani.ova
  })
      .then(res => {
        ElMessage.success(res.message)
        props.ani['themoviedbName'] = res.data['themoviedbName']
        props.ani['tmdb'] = res.data['tmdb']
      })
      .finally(() => {
        getThemoviedbNameLoading.value = false
      })
}

const tmdbSearchVisible = ref(false)
const tmdbSearchLoading = ref(false)
const tmdbIdInput = ref('')

const parsedTmdbId = computed(() => {
  const raw = tmdbIdInput.value.trim()
  if (!raw) {
    return ''
  }
  const urlMatch = raw.match(/themoviedb\.org\/(?:tv|movie)\/(\d+)/i)
  if (urlMatch) {
    return urlMatch[1]
  }
  const numMatch = raw.match(/^\d+$/)
  return numMatch ? numMatch[0] : raw
})

const searchThemoviedb = () => {
  tmdbIdInput.value = props.ani?.tmdb?.id ? String(props.ani.tmdb.id) : ''
  tmdbSearchVisible.value = true
}

const submitTmdbSearch = () => {
  const tmdbId = parsedTmdbId.value
  if (!tmdbId) {
    return
  }
  tmdbSearchLoading.value = true
  http.getThemoviedbName({
    tmdbId,
    ova: props.ani.ova
  })
      .then(res => {
        ElMessage.success(res.message)
        props.ani['themoviedbName'] = res.data['themoviedbName']
        props.ani['tmdb'] = res.data['tmdb']
        tmdbSearchVisible.value = false
      })
      .finally(() => {
        tmdbSearchLoading.value = false
      })
}

onMounted(() => {
  init()
})

const scrollbarRef = ref()

const init = () => {
  scrollbarRef.value?.setScrollTop(0)
  activeName.value = 'base'
}

const refreshAni = () => {
  http.refreshAni(props.ani)
      .then(res => {
        ElMessage.success(res.message)
      })
}

const downloadPathLoading = ref(false)
const downloadPath = () => {
  downloadPathLoading.value = true
  const newAni = JSON.parse(JSON.stringify(props.ani))
  newAni.customDownloadPath = false
  http.downloadPath(newAni)
      .then(res => {
        props.ani.customDownloadPathTemplate = res.data.downloadPath
      })
      .finally(() => {
        downloadPathLoading.value = false
      })
}

const getBgmNameLoading = ref(false)

const getBgmName = () => {
  getBgmNameLoading.value = true
  getBgmTitle(props.ani)
      .then(res => {
        props.ani.title = res.data
      })
      .finally(() => {
        getBgmNameLoading.value = false
      })
}

const mikanCallback = v => {
  const {subgroup, match, url} = v
  props.ani.url = url
  props.ani.subgroup = subgroup

  const newMatch = JSON.parse(match).map(s => `{{${subgroup}}}:${s}`)

  // 剔除旧的同字幕组规则
  props.ani.match = props.ani.match.filter(it => it.indexOf(`{{${subgroup}}}:`) !== 0)

  props.ani.match.push(...newMatch)
}

const scrape = (force) => {
  http.scrape(force, props.ani)
      .then(res => {
        ElMessage.success(res.message)
      })
}

const animeGardenShow = () => {
  const bgmUrl = props.ani.bgmUrl;
  animeGardenRef.value?.show(bgmUrl)
}

const aniBTShow = () => {
  const bgmUrl = props.ani.bgmUrl;
  aniBTRef.value?.show(bgmUrl)
}

const openUrl = (url) => window.open(url, '_blank', 'noopener,noreferrer')

const props = defineProps({
  ani: Object,
  editMode: {type: Boolean, default: false}
})
const emit = defineEmits(['callback'])
</script>

<style scoped>
.ani-editor {
  padding: 0 4px;
}

.ani-tabs :deep(.el-tabs__header) {
  margin-bottom: 14px;
}

.ani-tabs :deep(.el-tabs__nav-wrap::after),
.ani-tabs :deep(.el-tabs__active-bar) {
  display: none;
}

.ani-tabs :deep(.el-tabs__nav) {
  padding: 4px;
  gap: 4px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.ani-tabs :deep(.el-tabs__item) {
  height: 32px;
  padding: 0 16px !important;
  border-radius: 8px;
  border: 1px solid transparent;
  font-size: 13px;
  font-weight: 550;
  color: var(--el-text-color-regular);
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.ani-tabs :deep(.el-tabs__item:hover) {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.ani-tabs :deep(.el-tabs__item.is-active) {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.ani-tab-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.ani-tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  background: color-mix(in srgb, var(--el-color-primary) 16%, transparent);
  color: var(--el-color-primary);
}

.ani-scrollbar :deep(.el-scrollbar__view) {
  padding-right: 6px;
}

.ani-sections {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-bottom: 4px;
}

.ani-section {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.ani-section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.ani-section-header .ani-section-title {
  margin-bottom: 0;
}

.ani-section-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  letter-spacing: -0.01em;
}

.ani-form :deep(.el-form-item) {
  margin-bottom: 14px;
}

.ani-form :deep(.el-form-item.is-last-item) {
  margin-bottom: 0;
}

.ani-form :deep(.el-form-item__label) {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.change-title-button {
  width: 100%;
  justify-content: flex-end;
  display: flex;
  gap: 6px;
  margin-top: 8px;
}

.change-title-button :deep(.el-button + .el-button) {
  margin-left: 0;
}

.tmdb-group {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 6px;
}

.tmdb-group :deep(.el-button + .el-button) {
  margin-left: 0;
}

.tmdb-display-box {
  flex: 1;
  min-width: 0;
  height: 32px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 10px;
  border-radius: var(--el-border-radius-base);
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: border-color 0.16s ease;
}

.tmdb-display-box:hover {
  border-color: var(--app-border-hover);
}

.tmdb-id-badge {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.13);
}

.tmdb-id-badge.is-empty {
  font-family: inherit;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.tmdb-title-link {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 550;
  color: var(--el-color-primary);
  text-decoration: none;
  transition: opacity 0.15s ease;
}

.tmdb-title-link:hover {
  opacity: 0.85;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.tmdb-title-empty {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.tmdb-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.tmdb-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.tmdb-action-btn {
  flex-shrink: 0;
  padding-inline: 10px;
}

.tmdb-icon-btn {
  flex-shrink: 0;
}

@media (max-width: 600px) {
  .tmdb-group.is-tmdb-row {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }

  .tmdb-group.is-tmdb-row .tmdb-display-box {
    width: 100%;
    flex: none;
  }

  .tmdb-group.is-tmdb-row .tmdb-actions {
    width: 100%;
    justify-content: flex-end;
  }
}

.tmdb-search-dialog {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 2px;
}

.tmdb-search-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.tmdb-type-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.14);
}

.tmdb-current-id {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.tmdb-search-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.tmdb-search-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.tmdb-id-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12.5px;
}

.tmdb-search-hint {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.tmdb-search-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}

.tmdb-search-footer .el-button {
  margin-left: 0;
}

.rss-source-btns {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.rss-source-btns :deep(.el-button) {
  margin-left: 0;
  padding: 4px 7px;
}

.rss-input-row {
  width: 100%;
  display: flex;
  gap: 8px;
}

.rss-subgroup-input {
  width: 132px;
  flex-shrink: 0;
}

.rss-url-input {
  flex: 1;
  min-width: 0;
}

.ani-meta-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 14px;
}

.ani-meta-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.ani-meta-field :deep(.el-date-editor.el-input),
.ani-meta-field :deep(.el-input-number) {
  width: 100% !important;
}

.ani-meta-field label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.ani-switch-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 12px;
}

.ani-switch-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-regular);
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.ani-switch-card.is-on {
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 8%, transparent);
  color: var(--el-text-color-primary);
}

.custom-field-stack {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}

.custom-inline-row {
  gap: 8px;
}

.custom-path-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.custom-help-link {
  font-size: 12px;
}

.ani-policy-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.ani-policy-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 11px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.ani-policy-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.ani-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid var(--app-border);
}

.ani-footer-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.ani-footer-right :deep(.el-button + .el-button) {
  margin-left: 0;
}

.icon {
  width: 20px;
  height: 20px;
  border-radius: 6px;
}

@media (max-width: 720px) {
  .ani-meta-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .ani-switch-row {
    grid-template-columns: 1fr;
  }

  .rss-input-row {
    flex-direction: column;
  }

  .rss-subgroup-input {
    width: 100%;
  }
}
</style>
