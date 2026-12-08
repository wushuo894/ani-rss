<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="basic-block-title">快捷接口地址</div>
      <div class="action-cards-grid">
        <button type="button" class="quick-action-card" @click="copyEmbyApi">
          <span class="quick-card-icon is-emby">
            <el-icon><DocumentCopy/></el-icon>
          </span>
          <div class="quick-card-copy">
            <div class="quick-card-title">复制 Emby 自动点格子 API</div>
            <div class="quick-card-desc">Webhook 回调链接，自动同步观影记录</div>
          </div>
        </button>

        <button type="button" class="quick-action-card" @click="copyIcs">
          <span class="quick-card-icon is-ics">
            <el-icon><Calendar/></el-icon>
          </span>
          <div class="quick-card-copy">
            <div class="quick-card-title">复制 ICS 日历订阅</div>
            <div class="quick-card-desc">导入系统日历随时查看追番更新时间</div>
          </div>
        </button>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">站点与令牌</div>
      <div class="field-grid">
        <div class="basic-field">
          <label class="basic-field-label">Mikan 地址</label>
          <el-input v-model:model-value="props.config.mikanHost"
                    class="full-width mono-input"
                    placeholder="https://mikanani.me"/>
        </div>

        <div class="basic-field">
          <div class="field-label-row">
            <label class="basic-field-label">GitHub Token</label>
            <el-button
                :icon="Github"
                link
                type="primary"
                size="small"
                @click="openUrl('https://github.com/login/oauth/authorize?client_id=Ov23li1dD89l7iGKhYa3&redirect_uri=https://github-app.wushuo.top/&scope=read:user')">
              获取 Token
            </el-button>
          </div>
          <el-input v-model="props.config['githubToken']"
                    clearable
                    show-password
                    class="full-width mono-input"
                    placeholder="在此处输入 GitHub Token"/>
        </div>
      </div>
    </section>

    <section class="basic-block">
      <div class="basic-block-title">系统与维护</div>
      <div class="toggle-grid">
        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">自动更新</div>
            <div class="toggle-card-desc">每天 06:00 自动检查并更新程序</div>
          </div>
          <el-switch v-model:model-value="props.config.autoUpdate"/>
        </div>

        <div class="toggle-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">DEBUG 模式</div>
            <div class="toggle-card-desc">输出详细调试日志用于问题排查</div>
          </div>
          <el-switch v-model:model-value="props.config.debug"/>
        </div>
      </div>

      <div class="field-grid mt-12">
        <div class="basic-field">
          <label class="basic-field-label">最大日志条数</label>
          <el-select v-model:model-value="props.config.logsMax" class="full-width">
            <el-option v-for="it in [128, 256, 512]" :key="it" :label="`${it} 条`" :value="it"/>
          </el-select>
        </div>

        <div class="cache-card">
          <div class="toggle-card-copy">
            <div class="toggle-card-title">缓存清理</div>
            <div class="toggle-card-desc">清理现在不被使用的临时缓存</div>
          </div>
          <el-button :loading="clearCacheLoading" bg icon="Delete" @click="clearCache">
            清理
          </el-button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import {ElMessage} from "element-plus";
import {Calendar, DocumentCopy} from "@element-plus/icons-vue";
import {ref} from "vue";
import * as http from "@/js/http.js";
import {Github} from "@vicons/fa";
import {getBaseUrl} from "@/js/global.js";

let openUrl = (url) => window.open(url)

let clearCacheLoading = ref(false)
let clearCache = () => {
  clearCacheLoading.value = true
  http.clearCache()
      .then(res => {
        ElMessage.success(res.message);
      })
      .finally(() => {
        clearCacheLoading.value = false
      })
}

let copyEmbyApi = () => {
  let url = `${getBaseUrl()}api/embyWebHook?api-key=${props.config.apiKey}`;
  copy(url)
}

let copyIcs = () => {
  let url = `${getBaseUrl()}api/calendar.ics?api-key=${props.config.apiKey}`;
  copy(url)
}

let copy = (v) => {
  const input = document.createElement('input');
  input.value = v
  document.body.appendChild(input);
  input.select();
  document.execCommand('copy');
  document.body.removeChild(input);
  ElMessage.success('已复制')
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

.action-cards-grid,
.field-grid,
.toggle-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.quick-action-card {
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

.quick-action-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.quick-card-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}

.quick-card-icon.is-emby {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.quick-card-icon.is-ics {
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.14);
}

.quick-card-copy {
  min-width: 0;
  flex: 1;
}

.quick-card-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.quick-card-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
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

.toggle-card,
.cache-card {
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

.mt-12 {
  margin-top: 12px;
}

@media (max-width: 720px) {
  .action-cards-grid,
  .field-grid,
  .toggle-grid {
    grid-template-columns: 1fr;
  }
}
</style>
