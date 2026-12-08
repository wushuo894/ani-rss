<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="导入数据"
      width="min(480px, calc(100vw - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="false">
    <div class="import-dialog">
      <section class="import-section">
        <div class="import-section-label">选择订阅备份文件</div>

        <UploadView
            v-if="!data.filename"
            class="upload-trigger-block"
            url="api/uploadAndRead"
            :extensions="['json']"
            :callback="uploadCallback">
          <div class="upload-drop-card">
            <span class="upload-drop-icon">
              <el-icon><UploadFilled/></el-icon>
            </span>
            <div class="upload-drop-title">点击选择并上传 JSON 文件</div>
            <div class="upload-drop-desc">支持由 ANI-RSS 导出的订阅列表文件 (.json)</div>
          </div>
        </UploadView>

        <div v-else class="file-selected-card">
          <span class="file-selected-icon">
            <el-icon><Document/></el-icon>
          </span>
          <div class="file-selected-copy">
            <div class="file-selected-name">{{ data.filename }}</div>
            <div class="file-selected-meta">
              <span class="file-count-pill">共 {{ data.aniList.length }} 条订阅</span>
              <span class="file-ready-text">已就绪</span>
            </div>
          </div>
          <div class="file-selected-actions">
            <UploadView
                url="api/uploadAndRead"
                :extensions="['json']"
                :callback="uploadCallback">
              <el-button bg text size="small">重选</el-button>
            </UploadView>
            <el-button
                bg
                text
                size="small"
                icon="Close"
                title="移除文件"
                @click="clearFile"/>
          </div>
        </div>
      </section>

      <section v-if="data.filename" class="import-section">
        <div class="import-section-label">冲突处理策略</div>
        <div class="conflict-grid">
          <button
              type="button"
              class="conflict-card"
              :class="{ 'is-active': data.conflict === 'REPLACE' }"
              @click="data.conflict = 'REPLACE'">
            <div class="conflict-card-top">
              <span class="conflict-title">替换现有数据</span>
              <span class="conflict-radio"/>
            </div>
            <div class="conflict-desc">用导入的新数据覆盖同名现有订阅</div>
          </button>

          <button
              type="button"
              class="conflict-card"
              :class="{ 'is-active': data.conflict === 'SKIP' }"
              @click="data.conflict = 'SKIP'">
            <div class="conflict-card-top">
              <span class="conflict-title">跳过冲突数据</span>
              <span class="conflict-radio"/>
            </div>
            <div class="conflict-desc">保留现有订阅，仅导入不重复的新项</div>
          </button>
        </div>
      </section>
    </div>

    <template #footer>
      <div class="import-dialog-footer">
        <el-button bg text @click="dialogVisible = false">取消</el-button>
        <el-button
            type="primary"
            :loading="importDataLoading"
            :disabled="!data.filename"
            icon="Upload"
            @click="startImport">
          开始导入
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {getCurrentInstance, ref} from "vue";
import {Document, UploadFilled} from "@element-plus/icons-vue";
import {ElMessage} from "element-plus";
import {importAni} from "@/js/http.js";
import UploadView from "@/view/custom/UploadView.vue";

let importDataLoading = ref(false);

let startImport = () => {
  importDataLoading.value = true;
  importAni(data.value)
      .then(res => {
        ElMessage.success(res.message)
        if (instance.vnode.props.onCallback) {
          emit('callback')
        }
        window.$reLoadList?.()
        dialogVisible.value = false
      })
      .finally(() => {
        importDataLoading.value = false
      })
}

let dialogVisible = ref(false);
let data = ref({
  filename: '',
  aniList: [],
  conflict: 'REPLACE'
})

let clearFile = () => {
  data.value.filename = ''
  data.value.aniList = []
}

let uploadCallback = (res, file) => {
  let {code, message} = res
  if (code === 200) {
    data.value.filename = file.name
    data.value.aniList = JSON.parse(res.data)
    return
  }
  ElMessage.error(message)
}

let show = () => {
  data.value = {
    filename: '',
    aniList: [],
    conflict: 'REPLACE'
  }
  dialogVisible.value = true;
}

defineExpose({show})

const instance = getCurrentInstance()
const emit = defineEmits(['callback'])
</script>

<style scoped>
.import-dialog {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-top: 2px;
}

.import-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.import-section-label {
  font-size: 12px;
  font-weight: 600;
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
  padding: 24px 16px;
  border-radius: 12px;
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
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  margin-bottom: 2px;
}

.upload-drop-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.upload-drop-desc {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.file-selected-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 11px;
  border: 1px solid rgba(52, 211, 153, 0.34);
  background: rgba(52, 211, 153, 0.08);
}

.file-selected-icon {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: #34d399;
  background: rgba(52, 211, 153, 0.16);
}

.file-selected-copy {
  min-width: 0;
  flex: 1;
}

.file-selected-name {
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-selected-meta {
  margin-top: 4px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.file-count-pill {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.file-ready-text {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.file-selected-actions {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.file-selected-actions .el-button {
  margin-left: 0;
}

.conflict-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.conflict-card {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 13px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  text-align: left;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.conflict-card:hover {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.conflict-card.is-active {
  border-color: color-mix(in srgb, var(--el-color-primary) 45%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.conflict-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conflict-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.conflict-radio {
  width: 14px;
  height: 14px;
  flex-shrink: 0;
  border-radius: 50%;
  border: 2px solid var(--app-border-hover);
  position: relative;
  transition: border-color 0.16s ease;
}

.conflict-card.is-active .conflict-radio {
  border-color: var(--el-color-primary);
}

.conflict-card.is-active .conflict-radio::after {
  content: '';
  position: absolute;
  inset: 2px;
  border-radius: 50%;
  background: var(--el-color-primary);
}

.conflict-desc {
  font-size: 11px;
  line-height: 1.45;
  color: var(--el-text-color-secondary);
}

.import-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.import-dialog-footer .el-button {
  margin-left: 0;
}

@media (max-width: 520px) {
  .conflict-grid {
    grid-template-columns: 1fr;
  }
}
</style>
