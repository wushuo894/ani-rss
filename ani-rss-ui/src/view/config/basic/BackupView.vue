<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">自动备份配置</div>
          <div class="basic-desc">定期自动保存系统配置快照，降低误操作风险</div>
        </div>
        <el-switch v-model="props.config['configBackup']"/>
      </div>

      <div class="backup-day-row mt-12">
        <label class="basic-field-label">备份保留天数</label>
        <el-input-number v-model="props.config['configBackupDay']" :min="1" class="day-input">
          <template #suffix>
            <span>天</span>
          </template>
        </el-input-number>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">手动导出与导入</div>
      <div class="action-cards-grid">
        <button type="button" class="backup-action-card" @click="exportBackup">
          <span class="backup-card-icon is-export">
            <el-icon><Upload/></el-icon>
          </span>
          <div class="backup-card-copy">
            <div class="backup-card-title">导出设置</div>
            <div class="backup-card-desc">打包下载当前设置、订阅、下载记录与插件 (.zip)</div>
          </div>
        </button>

        <button type="button" class="backup-action-card is-danger" @click="importBackup">
          <span class="backup-card-icon is-import">
            <el-icon><Download/></el-icon>
          </span>
          <div class="backup-card-copy">
            <div class="backup-card-title">导入设置</div>
            <div class="backup-card-desc">上传备份包并覆盖现有设置与数据</div>
          </div>
        </button>
      </div>
      <UploadView ref="uploadRef" url="api/importBackup" :extensions="['zip']" :callback="callback"/>
    </section>
  </div>
</template>

<script setup>
import {authorization} from "@/js/global.js";
import {ElMessage, ElMessageBox} from "element-plus";
import {markRaw, ref} from "vue";
import {Download, Upload, WarnTriangleFilled} from "@element-plus/icons-vue";
import UploadView from "@/view/custom/UploadView.vue";

let uploadRef = ref()

let importBackup = () => {
  ElMessageBox.confirm(
      `<strong style="color: var(--el-color-danger);">
        将会覆盖掉现有的设置、订阅、下载记录与插件, 是否执意继续?
       </strong>`,
      '警告',
      {
        dangerouslyUseHTMLString: true,
        confirmButtonText: '继续',
        confirmButtonClass: 'is-text is-has-bg el-button--danger',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: 'warning',
        icon: markRaw(WarnTriangleFilled),
      }
  )
      .then(() => {
        uploadRef.value.selectAndUpload();
      })
}

let callback = res => {
  let {code, message} = res
  if (code !== 200) {
    ElMessage.error(message)
    return
  }
  ElMessage.success(message)
  setTimeout(() => {
    location.reload();
  }, 1000)
}

let exportBackup = () => {
  let element = document.createElement('a');
  element.href = `api/exportBackup?s=${authorization.value}`

  document.body.appendChild(element);

  element.click();

  document.body.removeChild(element);
}

let props = defineProps(['config'])
</script>

<style scoped>
.basic-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.basic-block {
  padding: 14px 16px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.basic-block-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.basic-block-title.no-margin {
  margin-bottom: 2px;
}

.block-header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.basic-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.backup-day-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.basic-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.day-input {
  width: 150px;
}

.action-cards-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.backup-action-card {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  text-align: left;
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease, background-color 0.16s ease;
}

.backup-action-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.backup-action-card.is-danger:hover {
  border-color: rgba(245, 108, 108, 0.35);
}

.backup-card-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}

.backup-card-icon.is-export {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.backup-card-icon.is-import {
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
}

.backup-card-copy {
  min-width: 0;
  flex: 1;
}

.backup-card-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.backup-card-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.mt-12 {
  margin-top: 12px;
}

@media (max-width: 720px) {
  .action-cards-grid {
    grid-template-columns: 1fr;
  }
}
</style>
