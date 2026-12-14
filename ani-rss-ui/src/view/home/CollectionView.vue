<template>
  <BgmView ref="bgmRef" @callback="bgmAdd"/>
  <CollectionPreviewView ref="collectionPreviewRef" v-model:data="data"/>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="添加合集"
      width="min(740px, calc(100vw - 24px))"
      class="collection-dialog">
    <div v-loading="loading" class="collection-shell">
      <div class="step-strip">
        <div class="step is-active" :class="{ 'is-done': data.show }">
          <span class="step-badge">
            <el-icon v-if="data.show"><Check/></el-icon>
            <template v-else>1</template>
          </span>
          <span>选择番剧</span>
        </div>
        <div class="step-line" :class="{ 'is-done': data.show }"/>
        <div class="step" :class="{ 'is-active': data.show, 'is-done': Boolean(data.filename) }">
          <span class="step-badge">
            <el-icon v-if="data.filename"><Check/></el-icon>
            <template v-else>2</template>
          </span>
          <span>上传种子</span>
        </div>
        <div class="step-line" :class="{ 'is-done': Boolean(data.filename) }"/>
        <div class="step" :class="{ 'is-active': Boolean(data.filename) }">
          <span class="step-badge">3</span>
          <span>预览并开始</span>
        </div>
      </div>

      <el-scrollbar max-height="min(64vh, 560px)" class="collection-scrollbar">
        <div class="collection-content">
          <el-alert v-if="collectionHint"
                    :title="collectionHint"
                    type="info" :closable="false" show-icon/>
          <section class="collection-block">
            <div class="block-head">
              <div>
                <div class="block-title">番剧信息</div>
                <div class="block-desc">输入关键词从 Bangumi 搜索并匹配番剧元数据</div>
              </div>
              <span class="block-pill">步骤 1</span>
            </div>

            <div class="search-row mt-12">
              <el-input
                  v-model:model-value="data.ani.title"
                  :disabled="rssButtonLoading"
                  placeholder="输入番剧名称，回车搜索 Bangumi"
                  clearable
                  @keyup.enter="bgmRef?.show(data.ani.title)"/>
              <el-button
                  :disabled="rssButtonLoading"
                  icon="Search"
                  type="primary"
                  @click="bgmRef?.show(data.ani.title)">
                搜索
              </el-button>
            </div>

            <template v-if="data.show">
              <div class="title-quick-row mt-10">
                <el-button
                    :loading="getBgmNameLoading"
                    bg
                    size="small"
                    icon="DocumentAdd"
                    text
                    @click="getBgmName">
                  使用 Bangumi 标题
                </el-button>
                <el-button
                    :disabled="data.ani.title === data.ani.themoviedbName || !data.ani.themoviedbName?.length"
                    bg
                    size="small"
                    icon="DocumentAdd"
                    text
                    @click="data.ani.title = data.ani.themoviedbName">
                  使用 TMDB 标题
                </el-button>
              </div>

              <div class="tmdb-bar mt-10">
                <span class="tmdb-label">TMDB</span>
                <div class="tmdb-value">
                  <el-link
                      v-if="data.ani?.tmdb?.id"
                      :href="`https://www.themoviedb.org/${data.ani.ova ? 'movie' : 'tv'}/${data.ani.tmdb.id}`"
                      target="_blank"
                      type="primary">
                    {{ data.ani.themoviedbName }}
                  </el-link>
                  <span v-else class="tmdb-empty">{{ data.ani.themoviedbName || '未匹配到 TMDB 条目' }}</span>
                </div>
                <el-button
                    :loading="getThemoviedbNameLoading"
                    bg
                    size="small"
                    icon="Refresh"
                    text
                    title="重新匹配 TMDB"
                    @click="getThemoviedbName"/>
              </div>
            </template>
          </section>

          <template v-if="data.show">
            <section class="collection-block">
              <div class="block-head">
                <div>
                  <div class="block-title">种子文件</div>
                  <div class="block-desc">上传合集种子后可自动识别字幕组并预览重命名结果</div>
                </div>
                <span class="block-pill">仅支持 .torrent</span>
              </div>

              <div class="mt-12">
                <div v-if="data.filename" class="uploaded-file-card">
                  <span class="uploaded-file-icon">
                    <el-icon><DocumentChecked/></el-icon>
                  </span>
                  <div class="uploaded-file-copy">
                    <div class="uploaded-file-name">{{ data.filename }}</div>
                    <div class="uploaded-file-sub">种子已解析，可直接预览或开始下载</div>
                  </div>
                  <div class="uploaded-file-actions">
                    <UploadView
                        url="api/uploadAndReadToBase64"
                        :extensions="['torrent']"
                        :callback="uploadCallback">
                      <el-button bg text size="small">重选</el-button>
                    </UploadView>
                    <el-button bg text size="small" type="danger" icon="Delete" @click="clearTorrent"/>
                  </div>
                </div>

                <UploadView
                    v-else
                    class="upload-trigger-block"
                    url="api/uploadAndReadToBase64"
                    :extensions="['torrent']"
                    :callback="uploadCallback">
                  <div class="upload-drop-card">
                    <span class="upload-drop-icon">
                      <el-icon><UploadFilled/></el-icon>
                    </span>
                    <div class="upload-drop-title">点击选择并上传 Torrent 种子文件</div>
                    <div class="upload-drop-desc">上传后自动提取字幕组名称，支持实时预览每集重命名</div>
                  </div>
                </UploadView>
              </div>
            </section>

            <section class="collection-block">
              <div class="block-head">
                <div>
                  <div class="block-title">下载与重命名配置</div>
                  <div class="block-desc">按需调整季数、集数偏移、过滤规则与保存路径</div>
                </div>
                <span class="block-pill">可按需修改</span>
              </div>

              <div class="grid-2 mt-12">
                <div class="field">
                  <label class="field-label">字幕组</label>
                  <el-input v-model:model-value="data.ani.subgroup" placeholder="字幕组" class="full-width"/>
                </div>
                <div class="field">
                  <label class="field-label">季</label>
                  <el-input-number v-model:model-value="data.ani.season" :min="0" class="full-width"/>
                </div>
                <div class="field">
                  <label class="field-label">集数偏移</label>
                  <el-input-number v-model:model-value="data.ani.offset" class="full-width"/>
                </div>
                <div class="field">
                  <label class="field-label">发行日期</label>
                  <el-date-picker v-model="data.ani.releaseDate" class="full-date-picker"/>
                </div>
              </div>

              <div class="grid-2 mt-12">
                <div class="toggle-card">
                  <div class="toggle-copy">
                    <div class="toggle-title">全局排除</div>
                    <div class="toggle-desc">应用系统全局排除正则</div>
                  </div>
                  <el-switch v-model:model-value="data.ani['globalExclude']"/>
                </div>
                <div class="toggle-card">
                  <div class="toggle-copy">
                    <div class="toggle-title">剧场版 / OVA</div>
                    <div class="toggle-desc">按单部电影或特别篇结构保存</div>
                  </div>
                  <el-switch v-model:model-value="data.ani.ova"/>
                </div>
              </div>

              <div class="sub-fields mt-12">
                <div class="field">
                  <label class="field-label">匹配规则</label>
                  <ExcludeView v-model:exclude="data.ani.match" :import-exclude="false"/>
                </div>

                <div class="field">
                  <label class="field-label">排除规则</label>
                  <ExcludeView v-model:exclude="data.ani.exclude" :import-exclude="true"/>
                </div>

                <div class="episode-grid">
                  <div class="field">
                    <label class="field-label">自定义集数正则</label>
                    <el-input v-model:model-value="data.ani.customEpisodeStr" class="full-width mono-input"/>
                  </div>
                  <div class="field">
                    <label class="field-label">分组索引</label>
                    <el-input-number v-model:model-value="data.ani.customEpisodeGroupIndex" class="full-width"/>
                  </div>
                </div>

                <div class="field">
                  <div class="field-head">
                    <label class="field-label">下载位置</label>
                    <el-button
                        :disabled="!data.ani.customDownloadPath"
                        :loading="downloadPathLoading"
                        bg
                        size="small"
                        icon="Refresh"
                        text
                        @click="downloadPath">
                      刷新路径
                    </el-button>
                  </div>
                  <el-input
                      v-model:model-value="data.ani.customDownloadPathTemplate"
                      :autosize="{ minRows: 2, maxRows: 4 }"
                      class="full-width mono-textarea"
                      type="textarea"/>
                </div>

                <div class="field">
                  <div class="field-head">
                    <div class="field-head-left">
                      <label class="field-label">自定义重命名模板</label>
                      <el-switch v-model="data.ani['customRenameTemplateEnable']" size="small"/>
                    </div>
                    <el-link
                        class="doc-link"
                        type="primary"
                        href="https://docs.wushuo.top/config/basic/rename#rename-template"
                        target="_blank">
                      详细说明 →
                    </el-link>
                  </div>
                  <el-input
                      v-model:model-value="data.ani['customRenameTemplate']"
                      :disabled="!data.ani['customRenameTemplateEnable']"
                      class="full-width mono-input"
                      placeholder="${title} S${seasonFormat}E${episodeFormat}"/>
                </div>

                <div class="field">
                  <label class="field-label">自定义标签</label>
                  <CustomTagsView :config="data.ani"/>
                </div>
              </div>
            </section>
          </template>
        </div>
      </el-scrollbar>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <div class="footer-status">
          <span class="footer-dot" :class="{ 'is-ready': Boolean(data.filename) }"/>
          <span class="footer-hint">
            {{ !data.show ? '请先搜索并选择番剧' : (!data.filename ? '上传种子后可预览重命名内容' : '已准备好，可预览或开始下载') }}
          </span>
        </div>
        <div class="footer-actions">
          <el-button
              :disabled="!data.filename"
              bg
              text
              icon="Grid"
              @click="collectionPreviewRef?.show">
            预览
          </el-button>
          <el-button
              :disabled="!data.filename"
              :loading="startLoading"
              icon="Download"
              type="primary"
              @click="start">
            开始下载
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {Check, DocumentChecked, UploadFilled} from "@element-plus/icons-vue";
import BgmView from "./BgmView.vue";
import ExcludeView from "@/view/config/ExcludeView.vue";
import CollectionPreviewView from "./CollectionPreviewView.vue";
import CustomTagsView from "@/view/config/CustomTagsView.vue";
import {aniData} from "@/js/ani.js";
import * as http from "@/js/http.js";
import {getBgmTitle} from "@/js/http.js";
import UploadView from "@/view/custom/UploadView.vue";

let start = () => {
  startLoading.value = true
  http.startCollection(data.value)
      .then((res) => {
        ElMessageBox.confirm(
            res.message,
            'success',
            {
              confirmButtonText: 'OK',
              confirmButtonClass: 'is-text is-has-bg el-button--primary',
              type: 'success',
              center: true,
              showCancelButton: false
            }
        )
      })
      .finally(() => {
        startLoading.value = false
      })
}

let downloadPathLoading = ref(false)
let downloadPath = () => {
  downloadPathLoading.value = true
  let newAni = JSON.parse(JSON.stringify(data.value.ani))
  newAni.customDownloadPath = false
  http.downloadPath(newAni)
      .then(res => {
        data.value.ani.customDownloadPathTemplate = res.data.downloadPath
      })
      .finally(() => {
        downloadPathLoading.value = false
      })
}

let collectionPreviewRef = ref()
let startLoading = ref(false);
let bgmRef = ref()
let rssButtonLoading = ref(false)
let loading = ref(false)

// 清空已经上传的种子文件及其 Base64 内容。
let clearTorrent = () => {
  data.value.filename = ''
  data.value.torrent = ''
}

let bgmAdd = (bgm) => {
  loading.value = true
  data.value.show = false
  data.value.torrent = ''
  data.value.filename = ''
  http.getAniBySubjectId(bgm['id'])
      .then((res) => {
        data.value.ani = res.data
        data.value.ani.subgroup = '未知字幕组'
        data.value.ani.customEpisode = true
        data.value.show = true
        data.value.ani.match = []
        data.value.ani.exclude = ['^(SPs?|CDs|Scans|PV|menu)/', 'Fonts|NCED|NCOP|迷你动画']
      })
      .finally(() => {
        loading.value = false
      })
}

let uploadCallback = (res, file) => {
  data.value.filename = file.name
  data.value.torrent = res.data
  // 获取字幕组
  http.getCollectionSubgroup(data.value)
      .then(res => {
        data.value.ani.subgroup = res.data
        if (res.data !== '未知字幕组') {
          ElMessage.success(`字幕组已更新为 ${res.data}`)
        }
      })
}

let data = ref({
  filename: '',
  torrent: '',
  ani: aniData,
  show: false,
})

let dialogVisible = ref(false)

const collectionHint = ref('')
let show = () => {
  Promise.all([http.config(), http.downloadPlugins()]).then(([config, plugins]) => {
    collectionHint.value = plugins.data?.[config.data.downloadToolType]?.params?.collectionHint || ''
  })
  data.value.show = false
  data.value.ani.title = ''
  data.value.torrent = ''
  data.value.filename = ''
  dialogVisible.value = true
}

let getBgmNameLoading = ref(false)

let getBgmName = () => {
  getBgmNameLoading.value = true
  getBgmTitle(data.value.ani)
      .then(res => {
        data.value.ani.title = res.data
      })
      .finally(() => {
        getBgmNameLoading.value = false
      })
}

let getThemoviedbNameLoading = ref(false)

let getThemoviedbName = () => {
  if (!data.value.ani.title.length) {
    return
  }

  getThemoviedbNameLoading.value = true
  http.getThemoviedbName(data.value.ani)
      .then(res => {
        ElMessage.success(res.message)
        data.value.ani['themoviedbName'] = res.data['themoviedbName']
        data.value.ani['tmdb'] = res.data['tmdb']
      })
      .finally(() => {
        getThemoviedbNameLoading.value = false
      })
}

defineExpose({show})
</script>

<style scoped>
.collection-shell {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.step-strip {
  display: flex;
  align-items: center;
  padding: 10px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.step {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-placeholder);
  white-space: nowrap;
}

.step-badge {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  color: var(--el-text-color-secondary);
}

.step.is-active {
  color: var(--el-text-color-primary);
}

.step.is-active .step-badge {
  color: #fff;
  border-color: transparent;
  background: var(--el-color-primary);
}

.step.is-done .step-badge {
  color: #fff;
  border-color: transparent;
  background: #10b981;
}

.step-line {
  height: 1px;
  flex: 1;
  margin: 0 12px;
  background: var(--app-border);
  transition: background-color 0.2s ease;
}

.step-line.is-done {
  background: color-mix(in srgb, #10b981 55%, var(--app-border));
}

.collection-scrollbar {
  padding-right: 4px;
}

.collection-content {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 2px 2px 6px;
}

.collection-block {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.block-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.block-title {
  font-size: 13.5px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.block-desc {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.block-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.search-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.title-quick-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.title-quick-row .el-button {
  margin-left: 0;
}

.tmdb-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.tmdb-label {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 700;
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.14);
}

.tmdb-value {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tmdb-empty {
  color: var(--el-text-color-secondary);
}

.upload-trigger-block {
  display: block;
  width: 100%;
}

.upload-drop-card {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 20px 16px;
  border-radius: 11px;
  border: 1px dashed var(--app-border-hover);
  background: var(--el-fill-color-lighter);
  text-align: center;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, transform 0.16s ease;
}

.upload-drop-card:hover {
  border-color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 7%, var(--el-fill-color-lighter));
  transform: translateY(-1px);
}

.upload-drop-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.upload-drop-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.upload-drop-desc {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.uploaded-file-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 13px;
  border-radius: 10px;
  border: 1px solid rgba(52, 211, 153, 0.34);
  background: rgba(52, 211, 153, 0.08);
}

.uploaded-file-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  color: #34d399;
  background: rgba(52, 211, 153, 0.16);
}

.uploaded-file-copy {
  min-width: 0;
  flex: 1;
}

.uploaded-file-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.uploaded-file-sub {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.uploaded-file-actions {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.uploaded-file-actions .el-button {
  margin-left: 0;
}

.grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 14px;
}

.episode-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 150px;
  gap: 12px;
}

.sub-fields {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.field-head-left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.doc-link {
  font-size: 12px;
}

.full-date-picker {
  width: 100% !important;
}

.toggle-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.toggle-copy {
  min-width: 0;
}

.toggle-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.toggle-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.mono-input :deep(.el-input__inner),
.mono-textarea :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.footer-status {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.footer-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--el-text-color-placeholder);
}

.footer-dot.is-ready {
  background: #34d399;
}

.footer-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.footer-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.footer-actions .el-button {
  margin-left: 0;
}

.mt-10 {
  margin-top: 10px;
}

.mt-12 {
  margin-top: 12px;
}

@media (max-width: 640px) {
  .grid-2,
  .episode-grid {
    grid-template-columns: 1fr;
  }

  .step-strip {
    padding: 8px 10px;
  }

  .step-line {
    margin: 0 6px;
  }
}
</style>
