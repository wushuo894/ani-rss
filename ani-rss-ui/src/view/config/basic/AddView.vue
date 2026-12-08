<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="basic-block-title">默认订阅行为</div>
      <div class="toggle-grid">
        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">只下载最新集</div>
            <div class="toggle-card-desc">添加订阅时默认仅抓取最新一集</div>
          </div>
          <el-switch v-model:model-value="props.config.downloadNew"/>
        </div>

        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">标题添加年份</div>
            <div class="toggle-card-desc">在番剧名称后附加发行年份</div>
          </div>
          <el-switch v-model:model-value="props.config.titleYear"/>
        </div>

        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">BGM 日语标题</div>
            <div class="toggle-card-desc">优先使用 Bangumi 原文日语名称</div>
          </div>
          <el-switch v-model:model-value="props.config['bgmJpName']"/>
        </div>

        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">自动上传</div>
            <div class="toggle-card-desc">新订阅默认启用下载后自动上传</div>
          </div>
          <el-switch v-model="props.config['upload']"/>
        </div>

        <div class="toggle-card" :class="{ 'is-disabled': props.config.importExclude }">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">开启全局排除</div>
            <div class="toggle-card-desc">新订阅直接应用全局排除规则</div>
          </div>
          <el-switch v-model:model-value="props.config.enabledExclude" :disabled="props.config.importExclude"/>
        </div>

        <div class="toggle-card" :class="{ 'is-disabled': props.config.enabledExclude }">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">导入全局排除</div>
            <div class="toggle-card-desc">将全局排除列表复制到单个订阅中</div>
          </div>
          <el-switch v-model:model-value="props.config.importExclude" :disabled="props.config.enabledExclude"/>
        </div>
      </div>

      <div class="field-grid mt-12">
        <div class="basic-field">
          <div class="field-label-row">
            <label class="basic-field-label">自动剧集偏移</label>
            <el-switch v-model:model-value="props.config.offset" size="small"/>
          </div>
          <el-select v-model="props.config['offsetType']" class="full-width">
            <el-option value="AUTO_OFFSET" label="Auto"/>
            <el-option value="BGM_OFFSET" label="Bangumi"/>
          </el-select>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">封面质量</label>
          <el-select v-model="props.config['bgmImageSize']" class="full-width">
            <el-option v-for="item in ['large','medium','common']" :key="item"
                       :value="item" :label="item"/>
          </el-select>
        </div>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">TMDB 匹配与标题</div>
      <div class="stack-cards">
        <div class="feature-card">
          <div class="feature-card-top">
            <div class="toggle-card-copy">
              <div class="toggle-card-title">TMDB ID</div>
              <div class="toggle-card-desc">自动获取 tmdbId，如：女仆冥土小姐。 [tmdbid=242143]</div>
            </div>
            <el-switch v-model="props.config.tmdbId"/>
          </div>
          <div class="chip-row">
            <label class="option-chip" :class="{ 'is-checked': props.config.tmdbIdPlexMode, 'is-disabled': !props.config.tmdbId }">
              <el-checkbox
                  :disabled="!props.config.tmdbId"
                  v-model="props.config.tmdbIdPlexMode"
                  label="Plex Mode"/>
            </label>
          </div>
        </div>

        <div class="feature-card">
          <div class="feature-card-top">
            <div class="toggle-card-copy">
              <div class="toggle-card-title">TMDB 标题</div>
              <div class="toggle-card-desc">自动使用 TMDB 的标题作为订阅名称</div>
            </div>
            <el-switch v-model:model-value="props.config.tmdb"/>
          </div>
          <div class="chip-row">
            <label class="option-chip" :class="{ 'is-checked': props.config['tmdbAnime'] }">
              <el-checkbox v-model="props.config['tmdbAnime']" label="仅获取动漫"/>
            </label>
            <label class="option-chip" :class="{ 'is-checked': props.config['tmdbOriginalName'] }">
              <el-checkbox v-model="props.config['tmdbOriginalName']" label="使用原标题"/>
            </label>
            <label class="option-chip" :class="{ 'is-checked': props.config['tmdbRomaji'] }">
              <el-checkbox v-model="props.config['tmdbRomaji']" label="优先获取罗马音"/>
            </label>
          </div>
        </div>
      </div>

      <div class="basic-field mt-12">
        <label class="basic-field-label">TMDB 语言</label>
        <el-select v-model:model-value="props.config['tmdbLanguage']" class="full-width">
          <el-option v-for="item in tmdb_i18n" :value="item.i18n_tag"
                     :label="`${item.native_name} (${item.i18n_tag})`"
                     :key="item.i18n_tag">
            <div class="lang-option">
              <span>{{ item.native_name }}</span>
              <el-text type="info" size="small">{{ item.i18n_tag }}</el-text>
            </div>
          </el-option>
        </el-select>
      </div>
    </section>

    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">自定义集数规则</div>
          <div class="toggle-card-desc">通过正则表达式提取集数并指定捕获组索引</div>
        </div>
        <el-switch v-model="props.config.customEpisode"/>
      </div>
      <div class="episode-rule-grid mt-12">
        <div class="basic-field">
          <label class="basic-field-label">匹配正则</label>
          <el-input v-model="props.config.customEpisodeStr" class="full-width mono-input"/>
        </div>
        <div class="basic-field">
          <label class="basic-field-label">分组索引</label>
          <el-input-number v-model="props.config.customEpisodeGroupIndex" class="full-width"/>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import {ElText} from "element-plus";
import {tmdb_i18n} from "@/js/tmdb-i18n.js";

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

.toggle-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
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
  transition: border-color 0.16s ease, opacity 0.16s ease;
}

.toggle-card.is-disabled {
  opacity: 0.58;
}

.toggle-card-copy {
  min-width: 0;
}

.toggle-card-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.toggle-card-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.field-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.episode-rule-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 150px;
  gap: 12px;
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

.stack-cards {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.feature-card {
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.feature-card-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.option-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, opacity 0.16s ease;
}

.option-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.option-chip.is-disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.lang-option {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.mt-12 {
  margin-top: 12px;
}

@media (max-width: 720px) {
  .toggle-grid,
  .field-grid,
  .episode-rule-grid {
    grid-template-columns: 1fr;
  }
}
</style>
