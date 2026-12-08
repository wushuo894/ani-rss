<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      width="min(420px, calc(100vw - 32px))"
      title="删除订阅">
    <div class="del-dialog-body">
      <div class="del-hero">
        <span class="del-hero-icon">
          <el-icon><Delete/></el-icon>
        </span>
        <div class="del-hero-copy">
          <div class="del-hero-title">
            {{ aniList.length === 1 ? '确认删除以下订阅？' : `确认删除选中的 ${aniList.length} 个订阅？` }}
          </div>
          <div class="del-hero-sub">删除后将停止该订阅的 RSS 自动追更</div>
        </div>
      </div>

      <div v-if="aniList.length === 1" class="del-target-card">
        <div class="del-target-title">{{ aniList[0].title }}</div>
        <span class="del-season-pill">第 {{ aniList[0].season }} 季</span>
      </div>

      <div v-else-if="aniList.length > 1" class="del-target-card is-multi">
        <div class="del-multi-list">
          <span v-for="item in aniList.slice(0, 3)" :key="item.id" class="del-multi-item">
            {{ item.title }}（第{{ item.season }}季）
          </span>
          <span v-if="aniList.length > 3" class="del-multi-more">
            等共 {{ aniList.length }} 个订阅
          </span>
        </div>
      </div>

      <label class="del-files-card" :class="{ 'is-checked': deleteFiles }">
        <el-checkbox v-model="deleteFiles" class="el-checkbox-danger">
          同时删除下载任务与本地已下载的文件
        </el-checkbox>
        <div class="del-files-hint">高危操作：勾选后将连同下载目录一并清除，无法恢复</div>
      </label>
    </div>

    <template #footer>
      <div class="del-dialog-footer">
        <el-button bg text @click="dialogVisible = false">取消</el-button>
        <el-button
            icon="Delete"
            :loading="okLoading"
            type="danger"
            @click="delAni">
          确认删除
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {getCurrentInstance, markRaw, ref} from "vue";
import * as http from "@/js/http.js";
import {deleteAni} from "@/js/http.js";
import {ElMessage, ElMessageBox} from "element-plus";
import {Delete} from "@element-plus/icons-vue";

const dialogVisible = ref(false)
const aniList = ref([])

let okLoading = ref(false)
let deleteFiles = ref(false)

const delAni = async () => {
  okLoading.value = true
  let ids = aniList.value.map(it => it['id'])
  let action = () => deleteAni(deleteFiles.value, ids)
      .then(res => {
        ElMessage.success(res.message)
        if (instance.vnode.props.onCallback) {
          emit('callback')
        } else {
          window.$reLoadList?.()
        }
        dialogVisible.value = false
      })
      .finally(() => {
        okLoading.value = false
      });

  if (!deleteFiles.value) {
    await action()
    return
  }

  let downloadPath = ''

  if (aniList.value.length === 1) {
    let res = await http.downloadPath(aniList.value[0])
    downloadPath = res.data['downloadPath']
  }

  ElMessageBox.confirm(
      `<strong style="color: var(--el-color-danger);">
        将会删除整个文件夹, 是否执意继续?
        <br>
        ${downloadPath}
       </strong>`,
      '警告',
      {
        dangerouslyUseHTMLString: true,
        confirmButtonText: '执意继续删除',
        confirmButtonClass: 'is-text is-has-bg el-button--danger',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: 'warning',
        icon: markRaw(Delete),
      }
  )
      .then(action)
      .finally(() => {
        okLoading.value = false
      })
}

const show = (anis) => {
  if (!anis.length) {
    ElMessage.error('未选择订阅')
    return
  }

  aniList.value = JSON.parse(JSON.stringify(anis))
  deleteFiles.value = false
  dialogVisible.value = true
}

defineExpose({
  show
})

const instance = getCurrentInstance()

const emit = defineEmits(['callback'])
</script>

<style scoped>
.del-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 2px;
}

.del-hero {
  display: flex;
  align-items: center;
  gap: 12px;
}

.del-hero-icon {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
  border: 1px solid rgba(248, 113, 113, 0.24);
}

.del-hero-copy {
  min-width: 0;
}

.del-hero-title {
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.35;
}

.del-hero-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.del-target-card {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding: 11px 13px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.del-target-title {
  min-width: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  line-height: 1.45;
  word-break: break-word;
}

.del-season-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 7px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.del-multi-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.del-multi-item {
  font-size: 12.5px;
  font-weight: 550;
  color: var(--el-text-color-primary);
  line-height: 1.4;
}

.del-multi-more {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.del-files-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.del-files-card.is-checked {
  border-color: rgba(245, 108, 108, 0.4);
  background: rgba(245, 108, 108, 0.08);
}

.del-files-card :deep(.el-checkbox) {
  height: auto;
  white-space: normal;
  align-items: center;
}

.del-files-hint {
  padding-left: 22px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.del-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}

.del-dialog-footer .el-button {
  margin-left: 0;
}
</style>
