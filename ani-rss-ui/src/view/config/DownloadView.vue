<template>
  <div
      class="download-settings-form full-width">
    <section class="settings-section settings-section-connection">
      <div class="settings-section-heading">
        <div>
          <h3>下载器连接</h3>
          <p class="settings-section-desc">选择下载工具并配置访问地址与鉴权凭据</p>
        </div>
        <div class="connection-header-actions">
          <span
              v-if="connectionTestStatus"
              class="connection-status-pill"
              :class="`is-${connectionTestStatus}`">
            <span class="connection-status-dot"/>
            {{ connectionTestStatus === 'success' ? '已连通' : '连接失败' }}
          </span>
          <el-button class="download-test-btn" @click="downloadLoginTest" :loading="downloadLoginTestLoading"
                     icon="Odometer">
            测试连接
          </el-button>
        </div>
      </div>

      <div class="tool-selector" role="radiogroup" aria-label="下载工具">
        <button
            v-for="tool in downloadTools"
            :key="tool.value"
            type="button"
            class="tool-card"
            :class="{ 'is-active': props.config.downloadToolType === tool.value }"
            @click="selectDownloadTool(tool.value)">
          <div class="tool-card-top">
            <span class="tool-card-title-group">
              <span class="tool-card-name">{{ tool.label }}</span>
              <span v-if="tool.plugin" class="tool-card-plugin-tag">插件</span>
            </span>
            <span v-if="props.config.downloadToolType === tool.value" class="tool-card-check">
              <el-icon><Check/></el-icon>
            </span>
          </div>
          <span class="tool-card-desc">{{ tool.desc }}</span>
        </button>
      </div>

      <div
          v-if="usePluginDynamicFields"
          class="connection-grid"
          :class="{ 'is-three-fields': currentPluginFields.length === 3 && !currentPluginFields.some(f => f.type === 'textarea') }">
        <div
            v-for="field in currentPluginFields"
            :key="field.key"
            class="connection-field"
            :class="{ 'connection-field-span-2': field.type === 'textarea' || field.span === 2 }">
          <label class="connection-field-label">
            <span>{{ field.label || field.key }}</span>
            <span v-if="field.required" class="field-required">*</span>
          </label>
          <div v-if="field.type === 'switch'" class="plugin-switch-wrap">
            <el-switch v-model="downloadPluginParams[field.key]"/>
          </div>
          <el-input-number
              v-else-if="field.type === 'number'"
              v-model="downloadPluginParams[field.key]"
              :min="field.min"
              :max="field.max"
              class="full-width"/>
          <el-select
              v-else-if="field.type === 'select'"
              v-model="downloadPluginParams[field.key]"
              :placeholder="field.placeholder || '请选择'"
              class="full-width">
            <el-option
                v-for="opt in normalizeOptions(field.options)"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"/>
          </el-select>
          <el-input
              v-else-if="field.type === 'textarea'"
              v-model="downloadPluginParams[field.key]"
              type="textarea"
              :autosize="{ minRows: 2, maxRows: 6 }"
              :placeholder="field.placeholder || ''"/>
          <el-input
              v-else-if="field.type === 'password'"
              v-model.trim="downloadPluginParams[field.key]"
              show-password
              autocomplete="new-password"
              :placeholder="field.placeholder || ''">
            <template #prefix>
              <el-icon class="el-input__icon">
                <Key/>
              </el-icon>
            </template>
          </el-input>
          <el-input
              v-else
              v-model.trim="downloadPluginParams[field.key]"
              autocomplete="new-password"
              :placeholder="field.placeholder || ''">
            <template v-if="/(host|url)$/i.test(field.key || '')" #prefix>
              <el-icon class="el-input__icon">
                <Link/>
              </el-icon>
            </template>
            <template v-else-if="/(username|user)$/i.test(field.key || '')" #prefix>
              <el-icon class="el-input__icon">
                <User/>
              </el-icon>
            </template>
          </el-input>
          <div v-if="field.desc" class="plugin-field-desc">{{ field.desc }}</div>
        </div>
      </div>

      <div
          v-else
          class="connection-grid"
          :class="{ 'is-three-fields': props.config.downloadToolType !== 'qBittorrent' && props.config.downloadToolType !== 'Aria2' }">
        <div class="connection-field connection-field-host">
          <label class="connection-field-label">访问地址</label>
          <el-input
              v-model.trim="props.config.downloadToolHost"
              placeholder="http://192.168.1.x:8080"
              autocomplete="new-password">
            <template #prefix>
              <el-icon class="el-input__icon">
                <Link/>
              </el-icon>
            </template>
          </el-input>
        </div>

        <div v-if="props.config.downloadToolType === 'qBittorrent'" class="connection-field">
          <label class="connection-field-label">ApiKey</label>
          <el-input
              v-model.trim="props.config.downloadToolPassword"
              placeholder="qbt_xxxx"
              show-password
              autocomplete="new-password">
            <template #prefix>
              <el-icon class="el-input__icon">
                <Key/>
              </el-icon>
            </template>
          </el-input>
        </div>

        <div v-else-if="props.config.downloadToolType === 'Aria2'" class="connection-field">
          <label class="connection-field-label">RPC 密钥</label>
          <el-input
              v-model.trim="props.config.downloadToolPassword"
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

        <template v-else>
          <div class="connection-field">
            <label class="connection-field-label">用户名</label>
            <el-input
                v-model.trim="props.config.downloadToolUsername"
                placeholder="username"
                autocomplete="new-password">
              <template #prefix>
                <el-icon class="el-input__icon">
                  <User/>
                </el-icon>
              </template>
            </el-input>
          </div>
          <div class="connection-field">
            <label class="connection-field-label">
              {{ props.config.downloadToolType === 'Transmission' ? '密码' : '密码 / Token' }}
            </label>
            <el-input
                v-model.trim="props.config.downloadToolPassword"
                :placeholder="props.config.downloadToolType === 'Transmission' ? 'password' : '密码或 API Token'"
                show-password
                autocomplete="new-password">
              <template #prefix>
                <el-icon class="el-input__icon">
                  <Key/>
                </el-icon>
              </template>
            </el-input>
          </div>
        </template>
      </div>

      <div
          v-if="props.config.downloadToolType === 'qBittorrent' && !(props.config.downloadToolPassword || '').startsWith('qbt_')"
          class="connection-warning">
        <el-alert show-icon type="warning" :closable="false">
          <template #title>
            ApiKey 未正确配置（qBittorrent ApiKey 应以 qbt_ 开头）
          </template>
        </el-alert>
      </div>
    </section>

    <section class="settings-section settings-section-padded">
      <div class="settings-section-heading">
        <div>
          <h3>保存与清理</h3>
          <p class="settings-section-desc">定义番剧存储路径模板与完成后自动清理规则</p>
        </div>
      </div>

      <div class="connection-grid">
        <div class="connection-field">
          <label class="connection-field-label">番剧保存位置</label>
          <el-input
              v-model.trim="props.config['downloadPathTemplate']"
              class="mono-input"
              placeholder="/Media/番剧/${letter}/${title}/Season ${season}">
            <template #prefix>
              <el-icon class="el-input__icon">
                <FolderOpened/>
              </el-icon>
            </template>
          </el-input>
          <el-alert
              v-if="!testPathTemplate(props.config['downloadPathTemplate'])"
              class="field-alert"
              type="warning"
              show-icon
              :closable="false"
              title="保存位置未包含模版变量，可能会导致下载位置错误"/>
        </div>

        <div class="connection-field">
          <label class="connection-field-label">剧场版保存位置</label>
          <el-input
              v-model.trim="props.config['ovaDownloadPathTemplate']"
              class="mono-input"
              placeholder="/Media/动画电影/${letter}/${title}">
            <template #prefix>
              <el-icon class="el-input__icon">
                <FolderOpened/>
              </el-icon>
            </template>
          </el-input>
          <el-alert
              v-if="!testPathTemplate(props.config['ovaDownloadPathTemplate'])"
              class="field-alert"
              type="warning"
              show-icon
              :closable="false"
              title="剧场版保存位置未包含模版变量，可能会导致下载位置错误"/>
        </div>
      </div>

      <div class="toggle-card" :class="{ 'is-active': props.config.delete }">
        <div class="toggle-card-header">
          <div>
            <div class="toggle-card-title">自动删除已完成任务</div>
            <p class="settings-help-text">
              自动清理已完成的任务；若同时开启 <strong>备用RSS</strong>，将自动删除对应洗版视频以完成
              <strong>主RSS</strong> 替换。
            </p>
          </div>
          <el-switch v-model:model-value="props.config.delete"/>
        </div>
        <div class="toggle-card-body" :class="{ 'is-disabled': !props.config.delete }">
          <div class="option-chip-row">
            <label class="option-chip" :class="{ 'is-checked': props.config.awaitStalledUP && props.config.delete }">
              <el-checkbox
                  v-model:model-value="props.config.awaitStalledUP"
                  :disabled="!props.config.delete"
                  label="等待做种完毕"/>
            </label>
            <label class="option-chip"
                   :class="{ 'is-checked': props.config.deleteStandbyRSSOnly && props.config.delete }">
              <el-checkbox
                  v-model:model-value="props.config.deleteStandbyRSSOnly"
                  :disabled="!props.config.delete"
                  label="仅在主RSS更新后删除备用RSS"/>
            </label>
          </div>
          <p class="settings-help-text">
            <strong>主RSS</strong> 将 <span class="download-danger-text">不会自动删除</span>，仅在其更新后删除对应备用RSS的任务与文件。
          </p>
        </div>
      </div>
    </section>

    <section class="settings-section settings-section-padded">
      <div class="settings-section-heading">
        <div>
          <h3>任务控制</h3>
          <p class="settings-section-desc">控制重试策略、并发上限、延迟与多文件过滤</p>
        </div>
      </div>

      <div class="task-number-grid">
        <div class="connection-field">
          <div class="field-label-row">
            <label class="connection-field-label">失败重试次数</label>
            <span class="field-hint">3 ~ 100 次</span>
          </div>
          <el-input-number v-model:model-value="props.config['downloadRetry']" :max="100" :min="3" class="full-width"/>
        </div>
        <div class="connection-field">
          <div class="field-label-row">
            <label class="connection-field-label">同时下载限制</label>
            <span class="field-hint">0 为不限制</span>
          </div>
          <el-input-number v-model:model-value="props.config.downloadCount" :min="0" class="full-width"/>
        </div>
        <div class="connection-field">
          <div class="field-label-row">
            <label class="connection-field-label">延迟下载</label>
            <span class="field-hint">单位：分钟</span>
          </div>
          <el-input-number v-model:model-value="props.config.delayedDownload" :min="0" class="full-width">
            <template #suffix>
              <span>分钟</span>
            </template>
          </el-input-number>
        </div>
      </div>

      <div class="toggle-card" :class="{ 'is-active': props.config.priorityKeywordsEnable }">
        <div class="toggle-card-header">
          <div>
            <div class="toggle-card-title">优先保留</div>
            <p class="settings-help-text">启用多文件种子的文件优先保留过滤规则</p>
          </div>
          <el-switch v-model:model-value="props.config.priorityKeywordsEnable"/>
        </div>
        <div v-if="props.config.priorityKeywordsEnable" class="toggle-card-body">
          <PrioKeysView
              v-model:keywords="props.config.priorityKeywords"
              :import-global="false"
              :show-text="true"
          />
        </div>
      </div>

      <div class="toggle-card">
        <div class="toggle-card-header is-compact">
          <div>
            <div class="toggle-card-title">自定义标签</div>
            <p class="settings-help-text">为下载器中创建的任务自动附加自定义标签</p>
          </div>
        </div>
        <div class="toggle-card-body">
          <CustomTagsView :config="props.config"/>
        </div>
      </div>
    </section>

    <section class="settings-section settings-section-advanced">
      <div class="settings-section-heading">
        <div>
          <h3>高级设置</h3>
          <p class="settings-section-desc">针对特定下载器的进阶行为与扩展参数</p>
        </div>
      </div>
      <div class="advanced-collapse-box">
        <el-collapse v-model="activeName">
          <el-collapse-item name="qBittorrent">
            <template #title>
              <div class="advanced-collapse-title">
                <span>qBittorrent 设置</span>
                <span class="advanced-badge">进阶</span>
              </div>
            </template>
            <q-bittorrent-view v-if="activeName.indexOf('qBittorrent') > -1" :config="props.config"/>
          </el-collapse-item>
        </el-collapse>
      </div>
    </section>
  </div>
</template>

<script setup>
import {computed, onMounted, ref, watch} from "vue";
import {ElMessage} from "element-plus";
import {Check, FolderOpened, Key, Link, User} from "@element-plus/icons-vue";
import qBittorrentView from "@/view/config/download/qBittorrentView.vue";
import PrioKeysView from "@/view/config/PrioKeysView.vue";
import CustomTagsView from "@/view/config/CustomTagsView.vue";
import * as http from "@/js/http.js";

const props = defineProps(['config'])

const offlineList = ref([
  {
    label: '115 开放平台',
    value: '115 Open'
  },
  {
    label: '115 网盘',
    value: '115 Cloud'
  },
  {
    label: '123 开放平台',
    value: '123 Open'
  },
  {
    label: '123 网盘',
    value: '123Pan'
  },
  {
    label: '迅雷',
    value: 'Thunder'
  },
  {
    label: 'PikPak',
    value: 'PikPak'
  }
])

const builtInToolMeta = {
  qBittorrent: {label: 'qBittorrent', desc: '推荐 · ApiKey 鉴权'},
  Transmission: {label: 'Transmission', desc: '轻量 · 账号密码鉴权'},
  Aria2: {label: 'Aria2', desc: '通用 · RPC 密钥鉴权'}
}

const downloadPluginMap = ref({})

// 构造下载器卡片项，内置下载器展示预设说明，外部插件自动标注“插件”徽标
const buildDownloadTool = name => {
  const meta = builtInToolMeta[name]
  if (meta) {
    return {label: meta.label, value: name, desc: meta.desc, plugin: false}
  }
  const pluginMeta = downloadPluginMap.value[name]
  return {
    label: pluginMeta?.name || name,
    value: name,
    desc: pluginMeta?.description || '扩展插件 · 自定义参数',
    plugin: true
  }
}

const downloadToolNames = ref(Object.keys(builtInToolMeta))
const downloadTools = computed(() => downloadToolNames.value.map(buildDownloadTool))

const currentDownloadPlugin = computed(() => {
  const type = props.config?.downloadToolType
  if (!type || builtInToolMeta[type]) {
    return null
  }
  return downloadPluginMap.value[type] || null
})

const currentPluginFields = computed(() => {
  const fields = currentDownloadPlugin.value?.params?.fields
  return Array.isArray(fields) ? fields : []
})

// 外部下载插件声明了 params.fields 时，使用自定义动态参数表单写入 downloadPluginParams
const usePluginDynamicFields = computed(() =>
    Boolean(currentDownloadPlugin.value) && currentPluginFields.value.length > 0
)

const downloadPluginParams = computed(() => {
  if (!props.config.downloadPluginParams || typeof props.config.downloadPluginParams !== 'object') {
    props.config.downloadPluginParams = {}
  }
  return props.config.downloadPluginParams
})

const normalizeOptions = options => {
  if (!Array.isArray(options)) {
    return []
  }
  return options.map(opt => {
    if (typeof opt === 'object' && opt !== null) {
      return {label: opt.label ?? String(opt.value ?? ''), value: opt.value}
    }
    return {label: String(opt), value: opt}
  })
}

watch(
    () => [props.config?.downloadToolType, currentPluginFields.value],
    () => {
      if (!usePluginDynamicFields.value) {
        return
      }
      const params = downloadPluginParams.value
      for (const field of currentPluginFields.value) {
        if (field.key && params[field.key] === undefined && field.default !== undefined) {
          params[field.key] = field.default
        }
      }
    },
    {immediate: true}
)

onMounted(() => {
  http.downloadTools()
      .then(res => {
        if (Array.isArray(res.data) && res.data.length > 0) {
          downloadToolNames.value = res.data
        }
      })
      .catch(() => {
      })
  http.downloadPlugins()
      .then(res => {
        if (Array.isArray(res.data)) {
          const map = {}
          for (const plugin of res.data) {
            if (plugin?.id) {
              map[plugin.id] = plugin
            }
          }
          downloadPluginMap.value = map
        }
      })
      .catch(() => {
      })
})

const downloadLoginTestLoading = ref(false)
const connectionTestStatus = ref('')

const selectDownloadTool = value => {
  props.config.downloadToolType = value
  connectionTestStatus.value = ''
}

const downloadLoginTest = () => {
  downloadLoginTestLoading.value = true
  connectionTestStatus.value = ''
  http.downloadLoginTest(props.config)
      .then(res => {
        connectionTestStatus.value = 'success'
        ElMessage.success(res.message)
      })
      .catch(() => {
        connectionTestStatus.value = 'error'
      })
      .finally(() => {
        downloadLoginTestLoading.value = false
      })
}

let testPathTemplate = (path) => {
  return new RegExp('\\$\{[A-z]+\}').test(path);
}

let activeName = ref([])
</script>

<style scoped>
.download-settings-form {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.settings-section {
  padding: 20px 24px 8px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface-strong);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
}

.settings-section-connection,
.settings-section-padded {
  padding-bottom: 20px;
}

.mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.field-alert {
  margin-top: 4px;
}

.field-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.field-hint {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
}

.task-number-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 16px;
}

.toggle-card {
  margin-top: 14px;
  padding: 14px 16px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.toggle-card.is-active {
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.toggle-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}

.toggle-card-header.is-compact {
  margin-bottom: 10px;
}

.toggle-card-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  margin-bottom: 2px;
}

.toggle-card-body {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: opacity 0.18s ease;
}

.toggle-card-header.is-compact + .toggle-card-body {
  margin-top: 0;
  padding-top: 0;
  border-top: none;
}

.toggle-card-body.is-disabled {
  opacity: 0.52;
}

.option-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.option-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.option-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.advanced-collapse-box {
  padding: 2px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.advanced-collapse-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
}

.advanced-badge {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.connection-header-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.connection-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}

.connection-status-pill.is-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border: 1px solid rgba(52, 211, 153, 0.28);
}

.connection-status-pill.is-error {
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
  border: 1px solid rgba(248, 113, 113, 0.28);
}

.connection-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.tool-selector {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 10px;
  margin-bottom: 16px;
}

.tool-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  padding: 12px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  text-align: left;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, transform 0.16s ease;
}

.tool-card:hover {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.tool-card.is-active {
  border-color: color-mix(in srgb, var(--el-color-primary) 42%, transparent);
  background: radial-gradient(200px circle at 100% 0%, color-mix(in srgb, var(--el-color-primary) 16%, transparent), transparent 72%),
  color-mix(in srgb, var(--el-color-primary) 8%, transparent);
}

.tool-card-top {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.tool-card-title-group {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.tool-card-plugin-tag {
  display: inline-flex;
  align-items: center;
  height: 17px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
  flex-shrink: 0;
}

.tool-card-name {
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.tool-card.is-active .tool-card-name {
  color: var(--el-color-primary);
}

.tool-card-check {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  color: #ffffff;
  background: var(--el-color-primary);
}

.tool-card-desc {
  max-width: 100%;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.connection-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px 16px;
}

.connection-field-span-2 {
  grid-column: 1 / -1;
}

.field-required {
  margin-left: 3px;
  color: var(--el-color-danger);
}

.plugin-switch-wrap {
  min-height: 32px;
  display: flex;
  align-items: center;
}

.plugin-field-desc {
  font-size: 11px;
  line-height: 1.45;
  color: var(--el-text-color-secondary);
}

.connection-grid.is-three-fields .connection-field-host {
  grid-column: 1 / -1;
}

.connection-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.connection-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.connection-warning {
  margin-top: 12px;
}

.settings-section-advanced {
  padding-bottom: 16px;
}

.settings-section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 18px;
  border-bottom: 1px solid var(--app-border);
}

.settings-section-heading h3 {
  margin: 0;
  color: var(--el-text-color-primary);
  font-size: 15px;
  font-weight: 650;
  letter-spacing: -0.01em;
  line-height: 1.4;
}

.settings-section-desc {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
}

.download-test-btn {
  flex-shrink: 0;
  border-color: var(--app-border);
  background: var(--el-fill-color-lighter);
}

.download-test-btn:hover {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.settings-stack {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

.settings-help-text {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}

.settings-subpanel {
  width: 100%;
  margin-top: 4px;
  padding: 10px 14px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  border-left: 3px solid color-mix(in srgb, var(--el-color-primary) 45%, transparent);
  background: var(--el-fill-color-lighter);
  transition: opacity 0.18s ease;
}

.settings-subpanel.is-disabled {
  opacity: 0.55;
  border-left-color: var(--app-border);
}

.download-danger-text {
  color: var(--el-color-danger);
  font-weight: 600;
}

.settings-section-advanced :deep(.el-collapse) {
  border-top: 0;
}

@media (max-width: 820px) {
  .task-number-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 700px) {
  .connection-grid {
    grid-template-columns: 1fr;
  }

  .tool-selector {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 4px;
    padding: 4px;
    border-radius: 11px;
    border: 1px solid var(--app-border);
    background: var(--el-fill-color-lighter);
  }

  .tool-card {
    padding: 8px 6px;
    border-radius: 8px;
    border-color: transparent;
    background: transparent;
    align-items: center;
    justify-content: center;
    text-align: center;
  }

  .tool-card:hover {
    transform: none;
    border-color: transparent;
    background: var(--el-fill-color-light);
  }

  .tool-card.is-active {
    border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
    background: color-mix(in srgb, var(--el-color-primary) 15%, transparent);
  }

  .tool-card-top {
    justify-content: center;
  }

  .tool-card-name {
    font-size: 12px;
    white-space: nowrap;
  }

  .tool-card-check,
  .tool-card-desc {
    display: none;
  }

  .settings-section {
    padding: 16px 14px 6px;
  }

  .settings-section-connection,
  .settings-section-padded {
    padding-bottom: 16px;
  }

  .settings-section-heading {
    margin-bottom: 14px;
    padding-bottom: 12px;
  }
}
</style>
