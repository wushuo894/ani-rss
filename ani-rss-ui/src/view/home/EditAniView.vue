<template>
  <el-dialog
      v-model="downloadPathDialogVisible"
      append-to-body
      align-center
      center
      width="min(440px, calc(100vw - 32px))"
      title="移动文件"
      @close="callback">
    <div class="move-dialog-body">
      <div class="move-hero">
        <span class="move-hero-icon">
          <el-icon><FolderOpened/></el-icon>
        </span>
        <div class="move-hero-copy">
          <div class="move-hero-title">检测到下载位置已发生改动</div>
          <div class="move-hero-desc">是否将已下载的文件移动到新的保存路径？</div>
        </div>
      </div>

      <div class="move-path-card">
        <div class="move-path-label">新下载位置</div>
        <div class="move-path-value">{{ downloadPath }}</div>
      </div>
    </div>

    <template #footer>
      <div class="move-dialog-footer">
        <el-button
            bg
            text
            @click="confirmMove(false)">
          不移动
        </el-button>
        <el-button
            type="danger"
            icon="Check"
            @click="confirmMove(true)">
          移动文件
        </el-button>
      </div>
    </template>
  </el-dialog>
  <el-dialog v-model="dialogVisible" append-to-body align-center title="修改订阅" center v-if="dialogVisible">
    <AniView v-model:ani="ani" edit-mode @callback="editChange"/>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {FolderOpened} from "@element-plus/icons-vue";
import AniView from "./AniView.vue";
import {aniData} from "@/js/ani.js";
import * as http from '@/js/http.js'

const emit = defineEmits(['load'])

const dialogVisible = ref(false)
const downloadPathDialogVisible = ref(false)

const ani = ref(aniData)

let move = ref(false)
let downloadPath = ref('')
let callback = ref(() => {
})

const confirmMove = (shouldMove) => {
  move.value = shouldMove
  editAni()
  downloadPathDialogVisible.value = false
}

const editChange = async (fun) => {
  callback.value = fun
  let req = await http.downloadPath(ani.value)
  downloadPath.value = req.data.downloadPath
  if (req.data.change) {
    downloadPathDialogVisible.value = true
    return
  }
  editAni()
}

const editAni = () => {
  let action = () => http.setAni(move.value, ani.value)
      .then(res => {
        ElMessage.success(res.message)
        window.$reLoadList?.()
        emit('load')
        dialogVisible.value = false
      })
      .finally(callback.value)

  if (!move.value) {
    action()
    return
  }

  ElMessageBox.confirm(
      '将会移动整个文件夹，是否执意继续？',
      '警告',
      {
        confirmButtonText: '执意继续移动',
        confirmButtonClass: 'el-button--danger',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: 'warning',
      }
  )
      .then(action)
      .catch(() => {})
}

const show = (item) => {
  ani.value = JSON.parse(JSON.stringify(item))
  ani.value.showDownlaod = true
  move.value = false
  dialogVisible.value = true
}

defineExpose({
  show
})
</script>

<style scoped>
.move-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 2px;
}

.move-hero {
  display: flex;
  align-items: center;
  gap: 12px;
}

.move-hero-icon {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.14);
  border: 1px solid rgba(245, 158, 11, 0.28);
}

.move-hero-copy {
  min-width: 0;
}

.move-hero-title {
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.35;
}

.move-hero-desc {
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.move-path-card {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.move-path-label {
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.move-path-value {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-primary);
  word-break: break-all;
}

.move-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.move-dialog-footer .el-button {
  margin-left: 0;
}
</style>
