<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">RSS 轮询与跳过</div>
          <div class="basic-desc">控制 RSS 定时刷新频率、超时时间以及自动过滤策略</div>
        </div>
        <el-switch v-model:model-value="props.config.rss"/>
      </div>

      <div class="field-grid mt-14">
        <div class="basic-field">
          <label class="basic-field-label">RSS 间隔</label>
          <el-input-number v-model:model-value="props.config.rssSleepMinutes"
                           :disabled="!props.config.rss"
                           :min="10"
                           class="full-width">
            <template #suffix>
              <span>分钟</span>
            </template>
          </el-input-number>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">RSS 超时</label>
          <el-input-number v-model:model-value="props.config['rssTimeout']"
                           :max="60"
                           :min="6"
                           class="full-width">
            <template #suffix>
              <span>秒</span>
            </template>
          </el-input-number>
        </div>
      </div>

      <div class="toggle-grid mt-12">
        <div class="toggle-card" :class="{ 'is-disabled': !props.config.rename }">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">自动跳过已下载文件</div>
            <div class="toggle-card-desc">
              需启用自动重命名，并确保下载器与本程序挂载路径一致
              <el-link
                  class="inline-link"
                  type="primary"
                  href="https://docs.wushuo.top/config/basic/rss#auto-skip"
                  target="_blank">
                详细说明 →
              </el-link>
            </div>
          </div>
          <el-switch v-model:model-value="props.config.fileExist" :disabled="!props.config.rename"/>
        </div>

        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">自动跳过 X.5 集</div>
            <div class="toggle-card-desc">跳过 0.5、12.5 等特别篇或总集篇剧集</div>
          </div>
          <el-switch v-model:model-value="props.config.skip5"/>
        </div>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">完结与总集数管理</div>
      <div class="stack-cards">
        <div class="feature-card">
          <div class="feature-card-top">
            <div class="toggle-card-copy">
              <div class="toggle-card-title">自动禁用订阅</div>
              <div class="toggle-card-desc">根据 Bangumi 获取总集数，当所有集数都已下载时自动禁用该订阅</div>
            </div>
            <el-switch v-model:model-value="props.config.autoDisabled"/>
          </div>

          <div class="feature-sub">
            <label class="option-chip" :class="{ 'is-checked': props.config['completed'], 'is-disabled': !props.config.autoDisabled }">
              <el-checkbox v-model="props.config['completed']"
                           :disabled="!props.config.autoDisabled"
                           label="订阅完结迁移"/>
            </label>
            <el-input v-model="props.config['completedPathTemplate']"
                      :disabled="!props.config.autoDisabled || !props.config['completed']"
                      class="full-width mono-input mt-8"
                      placeholder="完结后迁移路径模板"/>
          </div>
        </div>

        <div class="feature-card">
          <div class="feature-card-top">
            <div class="toggle-card-copy">
              <div class="toggle-card-title">自动更新总集数</div>
              <div class="toggle-card-desc">定期同步 Bangumi 上的最新总集数信息</div>
            </div>
            <el-switch v-model="props.config.updateTotalEpisodeNumber"/>
          </div>

          <div class="feature-sub">
            <label class="option-chip is-danger"
                   :class="{ 'is-checked': props.config.forceUpdateTotalEpisodeNumber, 'is-disabled': !props.config.updateTotalEpisodeNumber }">
              <el-checkbox v-model="props.config.forceUpdateTotalEpisodeNumber"
                           :disabled="!props.config.updateTotalEpisodeNumber"
                           class="el-checkbox-danger"
                           label="强制更新"/>
            </label>
          </div>
        </div>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">异常检测与备用源</div>
      <div class="stack-cards">
        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">遗漏检测</div>
            <div class="toggle-card-desc">总开关，若检测到 RSS 中集数出现遗漏会发送通知</div>
          </div>
          <el-switch v-model:model-value="props.config.omit"/>
        </div>

        <div class="feature-card">
          <div class="feature-card-top">
            <div class="toggle-card-copy">
              <div class="toggle-card-title">摸鱼检测</div>
              <div class="toggle-card-desc">检测到主 RSS 长时间未更新时发送通知，建议配合<strong>自动禁用订阅</strong>使用</div>
            </div>
            <el-switch v-model="props.config['procrastinating']"/>
          </div>

          <div class="feature-sub procrastinating-row">
            <el-input-number v-model="props.config['procrastinatingDay']"
                             :disabled="!props.config['procrastinating']"
                             :max="365"
                             :min="7"
                             class="day-input">
              <template #suffix>
                <span>天</span>
              </template>
            </el-input-number>
            <label class="option-chip"
                   :class="{ 'is-checked': props.config.procrastinatingMasterOnly, 'is-disabled': !props.config['procrastinating'] }">
              <el-checkbox
                  :disabled="!props.config['procrastinating']"
                  v-model="props.config.procrastinatingMasterOnly"
                  label="仅启用主 RSS 摸鱼检测"/>
            </label>
          </div>
        </div>

        <div class="feature-card">
          <div class="feature-card-top">
            <div class="toggle-card-copy">
              <div class="toggle-card-title">备用 RSS</div>
              <div class="toggle-card-desc">主字幕组延迟或缺失时自动回退到备用 RSS 源</div>
            </div>
            <el-switch v-model:model-value="props.config.standbyRss"/>
          </div>

          <div class="feature-sub standby-row">
            <label class="option-chip"
                   :class="{ 'is-checked': props.config['coexist'], 'is-disabled': !props.config.standbyRss }">
              <el-checkbox v-model="props.config['coexist']"
                           :disabled="!props.config.standbyRss"
                           label="多字幕组共存模式"/>
            </label>
            <el-link
                class="doc-link"
                type="primary"
                href="https://docs.wushuo.top/config/basic/rss#back-rss"
                target="_blank">
              详细说明 →
            </el-link>
          </div>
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

.toggle-card {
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
}

.toggle-card-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.inline-link {
  margin-left: 4px;
  font-size: 11px;
  vertical-align: baseline;
}

.doc-link {
  font-size: 12px;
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

.feature-sub {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.procrastinating-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.day-input {
  width: 140px;
}

.standby-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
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

.option-chip.is-danger.is-checked {
  border-color: rgba(245, 108, 108, 0.35);
  background: rgba(245, 108, 108, 0.1);
}

.option-chip.is-disabled {
  opacity: 0.55;
  cursor: not-allowed;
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
