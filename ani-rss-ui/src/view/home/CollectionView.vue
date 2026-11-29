<template>
  <BgmView ref="bgmRef" @callback="bgmAdd"/>
  <CollectionPreviewView ref="collectionPreviewRef" v-model:data="data"/>
  <el-dialog v-model="dialogVisible"
             class="collection-dialog"
             width="min(760px, calc(100vw - 32px))"
             :close-on-click-modal="false">
    <template #header>
      <div class="dialog-header">
        <div class="dialog-icon">
          <el-icon>
            <Collection/>
          </el-icon>
        </div>
        <div>
          <h2>添加合集</h2>
          <p>上传种子后，确认匹配规则与保存位置，再开始批量下载。</p>
        </div>
      </div>
    </template>
    <div v-loading="loading" class="collection-body">
      <el-scrollbar>
        <div class="collection-content">
          <div class="step-strip">
            <div class="step active"><b>1</b><span>选择番剧</span></div>
            <div class="step-line"></div>
            <div class="step" :class="{active: data.filename}"><b>2</b><span>上传种子</span></div>
            <div class="step-line"></div>
            <div class="step" :class="{active: data.filename}"><b>3</b><span>预览并开始</span></div>
          </div>
          <el-form @submit.prevent label-width="auto">
            <div class="form-section">
              <div class="section-heading">
                <div><span class="section-kicker">基础信息</span>
                  <h3>先选择要下载的番剧</h3></div>
                <span class="section-hint">支持从 Bangumi 搜索</span>
              </div>
              <el-form-item label="番剧名称" class="form-item-wide">
                <div class="full-width">
                  <div class="flex full-width">
                    <el-input
                        v-model:model-value="data.ani.title"
                        :disabled="rssButtonLoading"
                        placeholder="请勿留空"
                        @keyup.enter="bgmRef?.show(data.ani.title)"
                    />
                    <div style="width: 4px;"></div>
                    <el-button :disabled="rssButtonLoading" bg icon="Search" text type="primary"
                               @click="bgmRef?.show(data.ani.title)"/>
                  </div>
                  <div v-if="data.show" class="change-title-button">
                    <el-button :loading="getBgmNameLoading"
                               bg
                               icon="DocumentAdd" text @click="getBgmName">
                      使用Bangumi
                    </el-button>
                    <el-button :disabled="data.ani.title === data.ani.themoviedbName || !data.ani.themoviedbName.length"
                               bg
                               icon="DocumentAdd"
                               text
                               @click="data.ani.title = data.ani.themoviedbName">
                      使用TMDB
                    </el-button>
                  </div>
                </div>
              </el-form-item>
            </div>
            <template v-if="data.show">
              <div class="form-section">
                <div class="section-heading">
                  <div><span class="section-kicker">下载配置</span>
                    <h3>调整合集处理方式</h3></div>
                  <span class="section-hint">可按需修改</span>
                </div>
                <el-form-item label="TMDB">
                  <div class="flex full-width" style="justify-content: space-between;">
                    <div class="el-input is-disabled">
                      <div class="el-input__wrapper"
                           style="pointer-events: auto;cursor: auto;justify-content: left;padding: 0 11px;"
                           tabindex="-1">
                        <el-link v-if="data.ani?.tmdb?.id"
                                 :href="`https://www.themoviedb.org/${data.ani.ova ? 'movie' : 'tv'}/${data.ani.tmdb.id}`"
                                 target="_blank"
                                 type="primary">
                          {{ data.ani.themoviedbName }}
                        </el-link>
                        <span v-else>{{ data.ani.themoviedbName }}</span>
                      </div>
                    </div>
                    <div style="width: 4px;"></div>
                    <el-button :loading="getThemoviedbNameLoading" bg icon="Refresh" text @click="getThemoviedbName"/>
                  </div>
                </el-form-item>
                <el-form-item label="字幕组">
                  <div class="form-item-flex">
                    <el-input v-model:model-value="data.ani.subgroup" placeholder="字幕组" class="width-150"/>
                  </div>
                </el-form-item>
                <el-form-item label="季">
                  <div class="form-item-flex">
                    <el-input-number v-model:model-value="data.ani.season" :min="0" class="width-150"/>
                  </div>
                </el-form-item>
                <el-form-item label="集数偏移">
                  <div class="form-item-flex">
                    <el-input-number v-model:model-value="data.ani.offset"/>
                  </div>
                </el-form-item>
                <el-form-item label="日期">
                  <div class="form-item-flex">
                    <el-date-picker
                        v-model="data.ani.releaseDate"
                        style="max-width: 150px;"
                    />
                  </div>
                </el-form-item>
                <el-form-item label="匹配">
                  <ExcludeView v-model:exclude="data.ani.match" :import-exclude="false"/>
                </el-form-item>
                <el-form-item label="排除">
                  <ExcludeView v-model:exclude="data.ani.exclude" :import-exclude="true"/>
                </el-form-item>
                <el-form-item label="全局排除">
                  <el-switch v-model:model-value="data.ani['globalExclude']"/>
                </el-form-item>
                <el-form-item label="剧场版">
                  <el-switch v-model:model-value="data.ani.ova"/>
                </el-form-item>
                <el-form-item label="自定义集数规则">
                  <div class="flex full-width">
                    <el-input v-model:model-value="data.ani.customEpisodeStr"
                              class="full-width"/>
                    <div style="width: 4px;"></div>
                    <el-input-number v-model:model-value="data.ani.customEpisodeGroupIndex"/>
                  </div>
                </el-form-item>
                <el-form-item label="下载位置">
                  <div class="full-width">
                    <el-input v-model:model-value="data.ani.customDownloadPathTemplate" :autosize="{ minRows: 2}"
                              class="full-width"
                              type="textarea"/>
                  </div>
                  <div style="margin-top: 6px;">
                    <el-button :disabled="!data.ani.customDownloadPath"
                               :loading="downloadPathLoading" bg icon="Refresh"
                               text
                               @click="downloadPath"/>
                  </div>
                </el-form-item>
                <el-form-item label="重命名模版">
                  <div class="full-width">
                    <el-switch v-model="data.ani['customRenameTemplateEnable']"/>
                    <br>
                    <el-input v-model:model-value="data.ani['customRenameTemplate']"
                              :disabled="!data.ani['customRenameTemplateEnable']"
                              placeholder="${title} S${seasonFormat}E${episodeFormat}"/>
                    <br>
                    <el-link
                        style="font-size: var(--el-font-size-extra-small)"
                        type="primary"
                        href="https://docs.wushuo.top/config/basic/rename#rename-template"
                        target="_blank">
                      详细说明
                    </el-link>
                  </div>
                </el-form-item>
                <el-form-item label="自定义标签">
                  <CustomTagsView :config="data.ani"/>
                </el-form-item>
              </div>
              <div class="form-section upload-section">
                <div class="section-heading">
                  <div><span class="section-kicker">种子文件</span>
                    <h3>上传合集 Torrent</h3></div>
                  <span class="section-hint">仅支持 .torrent</span>
                </div>
                <el-form-item label="文件" class="form-item-wide">
                  <div v-if="data.filename" class="uploaded-file">
                    <el-icon>
                      <DocumentChecked/>
                    </el-icon>
                    <el-text line-clamp="1" class="filename">{{ data.filename }}</el-text>
                    <el-button link type="danger" @click="clearTorrent">移除</el-button>
                  </div>
                  <UploadView v-else
                              url="api/uploadAndReadToBase64"
                              :extensions="['torrent']"
                              :callback="uploadCallback">
                    <el-button type="primary"
                               icon="UploadFilled"
                               plain class="upload-button">
                      选择并上传种子
                    </el-button>
                  </UploadView>
                </el-form-item>
              </div>
            </template>
          </el-form>
        </div>
      </el-scrollbar>
    </div>
    <div class="dialog-footer">
      <span v-if="!data.filename" class="footer-hint">上传种子后可预览内容</span>
      <span v-else class="footer-hint">已准备好，可开始下载</span>
      <div class="footer-actions">
        <el-button :disabled="!data.filename" plain
                   icon="Grid"
                   @click="collectionPreviewRef?.show">
          预览
        </el-button>
        <el-button :disabled="!data.filename"
                   :loading="startLoading"
                   icon="Download"
                   type="primary" @click="start">
          开始下载
        </el-button>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {Collection, DocumentChecked} from "@element-plus/icons-vue";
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

let show = () => {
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
.change-title-button {
  width: 100%;
  justify-content: end;
  display: flex;
  margin-top: 12px;
}

.collection-dialog :deep(.el-dialog__header) {
  margin-right: 0;
  padding: 22px 26px 18px;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.collection-dialog :deep(.el-dialog__body) {
  padding: 0;
}

.dialog-header {
  display: flex;
  align-items: center;
  gap: 13px;
}

.dialog-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
  font-size: 22px;
}

.dialog-header h2 {
  margin: 0;
  color: var(--el-text-color-primary);
  font-size: 19px;
  font-weight: 700;
}

.dialog-header p {
  margin: 4px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.collection-body {
  height: min(610px, calc(100vh - 230px));
}

.collection-content {
  padding: 20px 26px 4px;
}

.step-strip {
  display: flex;
  align-items: center;
  margin-bottom: 22px;
}

.step {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--el-text-color-placeholder);
  font-size: 13px;
  white-space: nowrap;
}

.step b {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--el-fill-color);
  font-size: 12px;
}

.step.active {
  color: var(--el-color-primary);
}

.step.active b {
  color: #fff;
  background: var(--el-color-primary);
}

.step-line {
  height: 1px;
  flex: 1;
  margin: 0 10px;
  background: var(--el-border-color);
}

.form-section {
  padding: 18px 18px 5px;
  margin-bottom: 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
  background: var(--el-bg-color);
}

.section-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 16px;
}

.section-kicker {
  display: block;
  color: var(--el-color-primary);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .08em;
  text-transform: uppercase;
}

.section-heading h3 {
  margin: 3px 0 0;
  color: var(--el-text-color-primary);
  font-size: 15px;
}

.section-hint, .footer-hint {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.form-item-wide :deep(.el-form-item__content) {
  flex: 1;
  min-width: 0;
}

.upload-section {
  padding-bottom: 8px;
}

.uploaded-file {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--el-color-success-light-5);
  border-radius: 8px;
  color: var(--el-color-success);
  background: var(--el-color-success-light-9);
}

.uploaded-file .filename {
  flex: 1;
  color: var(--el-text-color-primary);
}

.upload-button {
  min-height: 42px;
  padding: 0 18px;
}

.dialog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 15px 26px 20px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.footer-actions {
  display: flex;
  gap: 8px;
}

@media (max-width: 600px) {
  .collection-content {
    padding: 16px 14px 2px;
  }

  .collection-dialog :deep(.el-dialog__header) {
    padding-inline: 18px;
  }

  .dialog-footer {
    align-items: flex-start;
    flex-direction: column;
    padding-inline: 18px;
  }

  .footer-actions {
    width: 100%;
  }

  .footer-actions .el-button {
    flex: 1;
  }

  .section-hint {
    display: none;
  }
}

.form-item-flex {
  width: 100%;
  display: flex;
  justify-content: end;
}

.filename {
  max-width: 300px;
  color: var(--el-color-info);
}

.el-button + .el-button {
  margin: 0;
}
</style>
