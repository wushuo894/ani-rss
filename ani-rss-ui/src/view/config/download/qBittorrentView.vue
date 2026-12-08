<template>
  <div class="qb-panel">
    <section class="qb-block">
      <div class="qb-block-title">速率限制</div>
      <div class="qb-grid-2">
        <div class="qb-field">
          <label class="qb-field-label">下载速度限制</label>
          <el-input-number v-model:model-value="props.config['dlLimit']" :min="0" class="full-width">
            <template #suffix>
              <span>KiB/s</span>
            </template>
          </el-input-number>
        </div>

        <div class="qb-field">
          <label class="qb-field-label">上传速度限制</label>
          <el-input-number v-model:model-value="props.config['upLimit']" :min="0" class="full-width">
            <template #suffix>
              <span>KiB/s</span>
            </template>
          </el-input-number>
        </div>
      </div>
    </section>

    <section class="qb-block">
      <div class="qb-block-header">
        <div class="qb-block-title no-margin">做种与分享限制</div>
        <span class="qb-hint-pill">-1 禁用 · -2 使用全局设置</span>
      </div>
      <div class="qb-grid-3 mt-12">
        <div class="qb-field">
          <label class="qb-field-label">分享率</label>
          <el-input-number v-model:model-value="props.config.ratioLimit" :min="-2" class="full-width"/>
        </div>

        <div class="qb-field">
          <label class="qb-field-label">总做种时长</label>
          <el-input-number v-model:model-value="props.config.seedingTimeLimit" :min="-2" class="full-width">
            <template #suffix>
              <span>分钟</span>
            </template>
          </el-input-number>
        </div>

        <div class="qb-field">
          <label class="qb-field-label">非活跃时长</label>
          <el-input-number v-model:model-value="props.config.inactiveSeedingTimeLimit" :min="-2" class="full-width">
            <template #suffix>
              <span>分钟</span>
            </template>
          </el-input-number>
        </div>
      </div>
    </section>

    <section class="qb-block">
      <div class="qb-block-title">文件与路径</div>
      <div class="qb-grid-2">
        <div class="qb-field">
          <label class="qb-field-label">内容布局</label>
          <el-select v-model:model-value="props.config.qbContentLayout" class="full-width">
            <el-option label="原始" value="Original"/>
            <el-option label="创建子文件夹" value="Subfolder"/>
            <el-option label="不创建子文件夹" value="NoSubfolder"/>
          </el-select>
        </div>

        <div class="qb-toggle-card" :class="{ 'is-disabled': props.config.downloadToolType !== 'qBittorrent' }">
          <div class="qb-toggle-copy">
            <div class="qb-toggle-title">qb 保存路径</div>
            <div class="qb-toggle-desc">开启后将使用 qBittorrent 的临时下载位置（最终下载位置不受影响）</div>
          </div>
          <el-switch v-model:model-value="props.config.qbUseDownloadPath"
                     :disabled="props.config.downloadToolType !== 'qBittorrent'"/>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
let props = defineProps(['config'])
</script>

<style scoped>
.qb-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.qb-block {
  padding: 13px 15px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.qb-block-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.qb-block-title {
  margin-bottom: 11px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.qb-block-title.no-margin {
  margin-bottom: 0;
}

.qb-hint-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.qb-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
  align-items: start;
}

.qb-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.qb-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.qb-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.qb-toggle-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: opacity 0.16s ease;
}

.qb-toggle-card.is-disabled {
  opacity: 0.58;
}

.qb-toggle-copy {
  min-width: 0;
}

.qb-toggle-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.qb-toggle-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.mt-12 {
  margin-top: 12px;
}

@media (max-width: 760px) {
  .qb-grid-2,
  .qb-grid-3 {
    grid-template-columns: 1fr;
  }
}
</style>
