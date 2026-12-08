<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="更换封面"
      width="min(680px, calc(100vw - 24px))">
    <div class="cover-layout">
      <div class="cover-preview-column">
        <div class="cover-preview">
          <el-image
              v-if="previewUrl"
              :alt="ani.title"
              :preview-src-list="[previewUrl]"
              :src="previewUrl"
              fit="cover"
              hide-on-click-modal>
            <template #error>
              <div class="cover-placeholder">
                <el-icon><Picture/></el-icon>
              </div>
            </template>
          </el-image>
          <div v-else class="cover-placeholder">
            <el-icon><Picture/></el-icon>
          </div>
          <span v-if="previewUrl" class="cover-preview-hint">点击放大</span>
        </div>
        <el-tooltip :content="ani.title" placement="bottom">
          <el-text class="cover-anime-title" truncated>{{ ani.title }}</el-text>
        </el-tooltip>
      </div>

      <div class="cover-controls">
        <section class="cover-source-card">
          <div class="cover-source-heading">
            <div class="cover-source-title">
              <el-icon class="cover-source-icon"><Link/></el-icon>
              <span>图片链接</span>
            </div>
            <p class="cover-source-desc">输入远程封面 URL，回车或点击拉取即可预览</p>
          </div>
          <div class="cover-url-row">
            <el-input
                v-model="ani.image"
                :prefix-icon="Link"
                clearable
                placeholder="https://lain.bgm.tv/pic/cover/1234.jpg"
                @keyup.enter="refreshCover"/>
            <el-button
                :disabled="!ani.image"
                :loading="refreshLoading"
                type="primary"
                plain
                icon="Refresh"
                @click="refreshCover">
              拉取
            </el-button>
          </div>
        </section>

        <section class="cover-source-card">
          <div class="cover-source-heading">
            <div class="cover-source-title">
              <el-icon class="cover-source-icon"><UploadFilled/></el-icon>
              <span>本地上传</span>
            </div>
            <p class="cover-source-desc">从本地选择自定义海报图片替换当前封面</p>
          </div>
          <UploadView
              class="cover-upload-wrap"
              url="api/upload"
              :extensions="['jpg', 'jpeg', 'png']"
              :callback="uploadCallback">
            <div class="cover-upload-trigger">
              <div class="cover-upload-icon">
                <el-icon><UploadFilled/></el-icon>
              </div>
              <div class="cover-upload-text">点击选择本地图片</div>
              <div class="cover-upload-hint">支持 JPG、JPEG、PNG 格式</div>
            </div>
          </UploadView>
        </section>
      </div>
    </div>

    <template #footer>
      <div class="cover-footer">
        <el-button @click="dialogVisible = false" bg text icon="Close">取消</el-button>
        <el-button :loading="saveLoading" type="primary" @click="save" icon="Check">
          保存
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from "vue";
import {ElMessage} from "element-plus";
import {Link, Picture, UploadFilled} from "@element-plus/icons-vue";
import {toApiFile} from "@/js/global.js";
import * as http from "@/js/http.js";
import UploadView from "@/view/custom/UploadView.vue";

const dialogVisible = ref(false)
const ani = ref({})
const time = ref()
const refreshLoading = ref(false)
const saveLoading = ref(false)
let sourceAni

const previewUrl = computed(() => ani.value.cover
    ? `${toApiFile(ani.value.cover)}&t=${time.value}`
    : '')

const refreshCover = () => {
  refreshLoading.value = true
  http.refreshCover(ani.value)
      .then(res => {
        time.value = new Date().getTime()
        ani.value.cover = res.data
      })
      .finally(() => {
        refreshLoading.value = false
      })
}

const uploadCallback = res => {
  const {code, message, data} = res
  if (code === 200) {
    ani.value.cover = data
    time.value = new Date().getTime()
    return
  }
  ElMessage.error(message)
}

const show = newAni => {
  sourceAni = newAni
  time.value = new Date().getTime()
  ani.value = JSON.parse(JSON.stringify(newAni))
  dialogVisible.value = true
}

const save = () => {
  saveLoading.value = true
  http.setAni(false, ani.value)
      .then(res => {
        ElMessage.success(res.message)
        if (sourceAni) {
          Object.assign(sourceAni, ani.value)
        }
        window.$reLoadList?.()
        dialogVisible.value = false
      })
      .finally(() => {
        saveLoading.value = false
      })
}

defineExpose({show})
</script>

<style scoped>
.cover-layout {
  min-width: 0;
  display: grid;
  grid-template-columns: 196px minmax(0, 1fr);
  gap: 20px;
  align-items: stretch;
}

.cover-preview-column {
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.cover-preview {
  position: relative;
  width: 196px;
  aspect-ratio: 2 / 3;
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background-color: var(--el-fill-color-lighter);
  box-shadow: 0 12px 28px rgba(0, 0, 0, 0.28);
}

.cover-preview :deep(.el-image) {
  width: 100%;
  height: 100%;
  display: block;
}

.cover-preview-hint {
  position: absolute;
  right: 8px;
  bottom: 8px;
  padding: 3px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 550;
  color: rgba(255, 255, 255, 0.92);
  background: rgba(12, 16, 24, 0.62);
  border: 1px solid rgba(255, 255, 255, 0.14);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.18s ease;
}

.cover-preview:hover .cover-preview-hint {
  opacity: 1;
}

.cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-placeholder);
  background-color: var(--el-fill-color-lighter);
  font-size: 34px;
}

.cover-anime-title {
  display: block;
  max-width: 196px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-align: center;
}

.cover-controls {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.cover-source-card {
  min-width: 0;
  padding: 15px 16px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.cover-source-heading {
  margin-bottom: 12px;
}

.cover-source-title {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--el-text-color-primary);
  font-size: 14px;
  font-weight: 650;
}

.cover-source-icon {
  color: var(--el-color-primary);
  font-size: 15px;
}

.cover-source-desc {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.cover-url-row {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}

.cover-url-row :deep(.el-button) {
  flex-shrink: 0;
  margin-left: 0;
}

.cover-upload-wrap {
  display: block;
  width: 100%;
}

.cover-upload-trigger {
  width: 100%;
  padding: 20px 16px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  border-radius: 10px;
  border: 1px dashed var(--app-border-hover);
  background: var(--app-surface);
  cursor: pointer;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.cover-upload-trigger:hover {
  border-color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 7%, transparent);
}

.cover-upload-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  margin-bottom: 4px;
}

.cover-upload-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.cover-upload-hint {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.cover-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.cover-footer :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 600px) {
  .cover-layout {
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
  }

  .cover-preview {
    width: min(176px, 52vw);
  }

  .cover-anime-title {
    max-width: min(240px, 80vw);
  }
}
</style>
