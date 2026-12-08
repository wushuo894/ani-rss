<template>
  <div class="proxy-page">
    <section class="proxy-header" :class="{ 'is-enabled': props.config.proxy }">
      <div class="proxy-header-copy">
        <div class="proxy-title-row">
          <h3>网络代理</h3>
          <span class="proxy-status-pill" :class="{ 'is-enabled': props.config.proxy }">
            <span class="proxy-status-dot"/>
            {{ props.config.proxy ? '已启用' : '未启用' }}
          </span>
        </div>
        <p class="proxy-desc">
          配置 HTTP 代理服务器与分流域名列表，用于访问 RSS 源、Bangumi 或 TMDB 等服务。
        </p>
      </div>
      <div class="proxy-header-switch">
        <el-switch v-model:model-value="props.config.proxy"/>
      </div>
    </section>

    <section class="proxy-block" :class="{ 'is-disabled': !props.config.proxy }">
      <div class="proxy-block-heading">
        <h4>服务器配置</h4>
        <span>代理主机地址与可选鉴权信息</span>
      </div>
      <div class="proxy-grid">
        <div class="proxy-field">
          <label class="proxy-field-label">主机 / IP</label>
          <el-input
              v-model.trim="props.config.proxyHost"
              :disabled="!props.config.proxy"
              placeholder="192.168.0.x"
              clearable/>
        </div>
        <div class="proxy-field proxy-field-port">
          <label class="proxy-field-label">端口</label>
          <el-input-number
              v-model:model-value="props.config.proxyPort"
              :disabled="!props.config.proxy"
              :min="1"
              :max="65535"
              class="full-width"/>
        </div>
        <div class="proxy-field">
          <label class="proxy-field-label">用户名</label>
          <el-input
              v-model.trim="props.config.proxyUsername"
              :disabled="!props.config.proxy"
              placeholder="可留空"
              autocomplete="new-password"
              clearable>
            <template #prefix>
              <el-icon class="el-input__icon">
                <User/>
              </el-icon>
            </template>
          </el-input>
        </div>
        <div class="proxy-field">
          <label class="proxy-field-label">密码</label>
          <el-input
              v-model.trim="props.config.proxyPassword"
              :disabled="!props.config.proxy"
              placeholder="可留空"
              show-password
              autocomplete="new-password">
            <template #prefix>
              <el-icon class="el-input__icon">
                <Key/>
              </el-icon>
            </template>
          </el-input>
        </div>
      </div>

      <div class="proxy-field proxy-list-field">
        <div class="proxy-field-header">
          <label class="proxy-field-label">代理域名列表</label>
          <span class="proxy-field-hint">每行一个域名</span>
        </div>
        <el-input
            class="proxy-textarea full-width"
            type="textarea"
            resize="none"
            :autosize="{ minRows: 4, maxRows: 8 }"
            placeholder="例如：&#10;mikanani.me&#10;mikanime.tv&#10;bgm.tv"
            v-model="props.config.proxyList"
            :disabled="!props.config.proxy"/>
      </div>
    </section>

    <section class="proxy-block">
      <div class="proxy-block-heading">
        <h4>连通性测试</h4>
        <span>选择常用站点或输入自定义 URL 验证代理响应与延迟</span>
      </div>
      <div class="proxy-test-container">
        <div class="proxy-test-controls">
          <el-select
              v-model:model-value="url"
              class="proxy-test-select"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="选择或输入测试地址"
              :disabled="testLoading">
            <el-option :value="it" :label="formatUrlLabel(it)" :key="it" v-for="it in urls">
              <div class="proxy-test-option">
                <span>{{ formatUrlLabel(it) }}</span>
                <el-text truncated size="small" type="info">{{ it }}</el-text>
              </div>
            </el-option>
          </el-select>
          <el-button
              type="primary"
              :disabled="!url"
              :loading="testLoading"
              @click="test"
              icon="Odometer">
            测试连接
          </el-button>
        </div>
        <div
            v-if="resultVisible"
            class="proxy-test-result"
            :class="{'is-success': resultOk, 'is-error': !resultOk}">
          <div class="proxy-test-result-main">
            <el-icon class="proxy-test-result-icon">
              <CircleCheck v-if="resultOk"/>
              <Warning v-else/>
            </el-icon>
            <div class="proxy-test-result-content">
              <div class="proxy-test-result-title">{{ resultTitle }}</div>
              <el-text class="proxy-test-result-url" truncated size="small" type="info">{{ testedUrl }}</el-text>
            </div>
          </div>
          <div class="proxy-test-metrics">
            <span class="metric-badge" :class="resultOk ? 'is-success' : 'is-error'">{{ statusLabel }}</span>
            <span class="metric-badge">{{ timeLabel }}</span>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from "vue";
import {ElMessage, ElText} from "element-plus";
import {CircleCheck, Key, User, Warning} from "@element-plus/icons-vue";
import {testProxy} from "@/js/http.js";
import {base64Encode} from "@/js/global.js";

const urls = ref([
  'https://mikanani.me',
  'https://mikanime.tv',
  'https://nyaa.si',
  'https://acg.rip',
  'https://github.com',
  'https://www.google.com',
  'https://bgm.tv',
  'https://www.themoviedb.org'
])

const url = ref('')
const testResult = ref(null)
const testError = ref('')
const testedUrl = ref('')

onMounted(() => {
  url.value = urls.value[0]
})

const testLoading = ref(false)

const resultVisible = computed(() => Boolean(testResult.value || testError.value))
const resultStatus = computed(() => Number(testResult.value?.status || 0))
const hasStatus = computed(() => resultStatus.value > 0)
const resultOk = computed(() => !testError.value && hasStatus.value && resultStatus.value < 400)
const resultTitle = computed(() => {
  if (testError.value) {
    return testError.value
  }
  if (!hasStatus.value) {
    return '连接失败'
  }
  return testResult.value?.title || (resultOk.value ? '连接成功' : '响应异常')
})
const statusLabel = computed(() => hasStatus.value ? `HTTP ${resultStatus.value}` : '无状态')
const timeLabel = computed(() => {
  const time = testResult.value?.time
  return Number.isFinite(Number(time)) ? `${time} ms` : '-- ms'
})

const formatUrlLabel = value => {
  try {
    return new URL(normalizeUrl(value)).hostname
  } catch {
    return value
  }
}

const normalizeUrl = value => {
  const text = (value || '').trim()
  if (!text) {
    return ''
  }
  return /^https?:\/\//i.test(text) ? text : `https://${text}`
}

const test = () => {
  const testUrl = normalizeUrl(url.value)
  if (!testUrl) {
    return
  }

  testLoading.value = true
  testResult.value = null
  testError.value = ''
  url.value = testUrl
  testedUrl.value = testUrl

  testProxy(base64Encode(testUrl), props.config)
      .then(res => {
        testResult.value = res.data || {}
        if (resultOk.value) {
          ElMessage.success('测试成功')
          return
        }
        ElMessage.warning('测试异常')
      })
      .catch(error => {
        testError.value = error.message || '测试失败'
      })
      .finally(() => {
        testLoading.value = false
      })
}

const props = defineProps(['config'])
</script>

<style scoped>
.proxy-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.proxy-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: border-color 0.2s ease, background-color 0.2s ease;
}

.proxy-header.is-enabled {
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
  background:
      radial-gradient(320px circle at 0% 0%, color-mix(in srgb, var(--el-color-primary) 12%, transparent), transparent 68%),
      var(--el-fill-color-lighter);
}

.proxy-header-copy {
  min-width: 0;
  flex: 1;
}

.proxy-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.proxy-title-row h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.4;
}

.proxy-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.proxy-status-pill.is-enabled {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border-color: rgba(52, 211, 153, 0.28);
}

.proxy-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.proxy-desc {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.55;
  color: var(--el-text-color-secondary);
}

.proxy-header-switch {
  flex-shrink: 0;
}

.proxy-block {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: opacity 0.2s ease;
}

.proxy-block.is-disabled {
  opacity: 0.62;
}

.proxy-block-heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--app-border);
}

.proxy-block-heading h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.proxy-block-heading span {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.proxy-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(160px, 0.65fr);
  gap: 14px 16px;
}

.proxy-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.proxy-field-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.proxy-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.proxy-field-hint {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
}

.proxy-list-field {
  margin-top: 14px;
}

.proxy-textarea :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.65;
  padding: 10px 12px;
}

.proxy-test-container {
  width: 100%;
  min-width: 0;
}

.proxy-test-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.proxy-test-select {
  flex: 1;
  min-width: 220px;
}

.proxy-test-option {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.proxy-test-result {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  padding: 11px 14px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background-color: var(--app-surface);
}

.proxy-test-result.is-success {
  border-color: rgba(52, 211, 153, 0.3);
  background-color: rgba(52, 211, 153, 0.08);
}

.proxy-test-result.is-error {
  border-color: rgba(248, 113, 113, 0.32);
  background-color: rgba(248, 113, 113, 0.08);
}

.proxy-test-result-main {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
}

.proxy-test-result-icon {
  flex-shrink: 0;
  font-size: 18px;
}

.is-success .proxy-test-result-icon {
  color: #34d399;
}

.is-error .proxy-test-result-icon {
  color: #f87171;
}

.proxy-test-result-content {
  min-width: 0;
}

.proxy-test-result-title {
  overflow: hidden;
  color: var(--el-text-color-primary);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.proxy-test-result-url {
  max-width: 100%;
}

.proxy-test-metrics {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 6px;
}

.metric-badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.metric-badge.is-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border-color: rgba(52, 211, 153, 0.28);
}

.metric-badge.is-error {
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
  border-color: rgba(248, 113, 113, 0.28);
}

@media (max-width: 700px) {
  .proxy-grid {
    grid-template-columns: 1fr;
  }

  .proxy-test-controls,
  .proxy-test-result {
    align-items: stretch;
    flex-direction: column;
  }

  .proxy-test-select {
    width: 100%;
    min-width: 0;
  }

  .proxy-test-metrics {
    align-self: flex-start;
  }
}
</style>
