<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">自动刮削</div>
          <div class="basic-desc">自动抓取番剧元数据与海报，配合媒体服务器展示</div>
        </div>
        <el-switch v-model="props.config['scrape']"/>
      </div>

      <div class="scrape-row mt-14">
        <div class="basic-field">
          <label class="basic-field-label">追更天数</label>
          <el-input-number v-model="props.config['followDay']" :min="1" class="full-width">
            <template #suffix>
              <span>天</span>
            </template>
          </el-input-number>
          <div class="basic-desc">自动强制刮削最近更新集的元数据</div>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">附加元数据</label>
          <div class="chip-wrap">
            <label class="option-chip" :class="{ 'is-checked': props.config['bangumiIniEnabled'] }">
              <el-checkbox label="bangumi.ini" v-model="props.config['bangumiIniEnabled']"/>
            </label>
          </div>
          <div class="basic-desc">在目录中生成 bangumi.ini 信息文件</div>
        </div>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">TMDB 接口配置</div>
      <div class="field-grid">
        <div class="basic-field">
          <label class="basic-field-label">TMDB API 地址</label>
          <el-input v-model:model-value="props.config['tmdbApi']"
                    class="full-width mono-input"
                    placeholder="https://api.themoviedb.org"/>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">TMDB 图片代理地址</label>
          <el-input v-model:model-value="props.config['tmdbImage']"
                    class="full-width mono-input"
                    placeholder="https://image.tmdb.org"/>
        </div>

        <div class="basic-field span-2">
          <label class="basic-field-label">TMDB API Key</label>
          <el-input v-model:model-value="props.config['tmdbApiKey']"
                    class="full-width mono-input"
                    show-password
                    placeholder="请自备 API 密钥，留空使用系统默认"/>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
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

.scrape-row,
.field-grid {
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

.basic-field.span-2 {
  grid-column: span 2;
}

.basic-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.chip-wrap {
  display: flex;
  align-items: center;
  min-height: 32px;
}

.option-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.option-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.mt-14 {
  margin-top: 14px;
}

@media (max-width: 720px) {
  .scrape-row,
  .field-grid {
    grid-template-columns: 1fr;
  }

  .basic-field.span-2 {
    grid-column: auto;
  }
}
</style>
