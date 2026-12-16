<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">自动重命名</div>
          <div class="basic-desc">自动按模板整理下载完成的番剧文件名，方便媒体库刮削</div>
        </div>
        <el-switch v-model:model-value="props.config.rename"/>
      </div>

      <div class="field-grid mt-14">
        <div class="basic-field">
          <label class="basic-field-label">重命名间隔</label>
          <el-input-number v-model:model-value="props.config['renameSleepSeconds']"
                           :disabled="!props.config.rename"
                           :min="5"
                           class="full-width">
            <template #suffix>
              <span>秒</span>
            </template>
          </el-input-number>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">最大文件名长度（0 不限）</label>
          <el-input-number v-model:model-value="props.config.maxFileNameBytes"
                           :min="0"
                           class="full-width">
            <template #suffix>
              <span>字节</span>
            </template>
          </el-input-number>
        </div>
      </div>

      <div class="basic-field mt-12">
        <div class="field-label-row">
          <label class="basic-field-label">重命名模板</label>
          <el-link
              class="doc-link"
              type="primary"
              href="https://docs.wushuo.top/config/basic/rename#rename-template"
              target="_blank">
            详细说明 →
          </el-link>
        </div>
        <el-input v-model:model-value="props.config.renameTemplate"
                  class="full-width mono-input"
                  placeholder="${title} S${seasonFormat}E${episodeFormat}"/>
        <el-alert
            v-if="!testRenameTemplate(props.config.renameTemplate)"
            class="mt-8"
            type="warning"
            show-icon
            :closable="false">
          <template #title>
            模板内至少需要保留 S${seasonFormat}E${episodeFormat} or S${season}E${episode} 否则会导致无法正常重命名
          </template>
        </el-alert>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">文件名清理</div>
      <div class="toggle-grid">
        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">剔除年份</div>
            <div class="toggle-card-desc">重命名时剔除年份，如 (2024)</div>
          </div>
          <el-switch v-model:model-value="props.config.renameDelYear"/>
        </div>

        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">剔除 TMDB ID</div>
            <div class="toggle-card-desc">重命名时剔除 tmdbid，如 [tmdbid=242143]</div>
          </div>
          <el-switch v-model:model-value="props.config.renameDelTmdbId"/>
        </div>
      </div>
    </section>

    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">字幕独立文件夹</div>
          <div class="basic-desc">将外挂字幕归档至单独子目录（仅支持 qBittorrent）</div>
        </div>
        <el-switch v-model:model-value="props.config.subtitleIndependentFolderEnabled"/>
      </div>

      <div class="basic-field mt-12">
        <label class="basic-field-label">子文件夹名称</label>
        <el-input v-model="props.config.subtitleIndependentFolderName"
                  class="full-width mono-input"
                  placeholder="Subtitles"/>
      </div>
    </section>
  </div>
</template>

<script setup>
let testRenameTemplate = renameTemplate => {
  if (!renameTemplate) {
    return false;
  }
  let test = [
    'S${season}E${episode}',
    'S${seasonFormat}E${episodeFormat}'
  ]
  for (let s of test) {
    if (renameTemplate.indexOf(s) > -1) {
      return true;
    }
  }
  return false;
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

.field-grid,
.toggle-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.basic-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.basic-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.doc-link {
  font-size: 12px;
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

.toggle-card-copy {
  min-width: 0;
}

.toggle-card-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.toggle-card-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.mt-8 {
  margin-top: 8px;
}

.mt-12 {
  margin-top: 12px;
}

.mt-14 {
  margin-top: 14px;
}

@media (max-width: 720px) {
  .field-grid,
  .toggle-grid {
    grid-template-columns: 1fr;
  }
}
</style>
