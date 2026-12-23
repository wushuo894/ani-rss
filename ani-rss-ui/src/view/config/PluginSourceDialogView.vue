<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      destroy-on-close
      title="管理插件源"
      width="min(680px, calc(100vw - 24px))">
    <div v-loading="loading" class="source-dialog-body">
      <div class="source-section">
        <div class="source-section-label">内置源</div>
        <div class="source-official-card">
          <div class="source-official-main">
            <div class="source-official-title">
              <span>{{ official.name }}</span>
              <el-tag size="small" type="success" effect="plain">内置</el-tag>
            </div>
            <div class="source-official-url" :title="official.url">{{ official.url }}</div>
          </div>
        </div>
      </div>

      <div class="source-section">
        <div class="source-section-head">
          <span class="source-section-label">第三方自定义源（{{ customList.length }}）</span>
          <el-button size="small" type="primary" plain icon="Plus" @click="addRow">
            添加源
          </el-button>
        </div>

        <div v-if="!customList.length" class="source-empty">
          暂未添加第三方插件源，点击右上角「添加源」即可添加。
        </div>

        <div v-else class="source-list">
          <div v-for="(item, idx) in customList" :key="idx" class="source-row">
            <div class="source-row-inputs">
              <el-input
                  v-model.trim="item.name"
                  class="source-name-input"
                  maxlength="32"
                  placeholder="源名称（如：社区源）"/>
              <el-input
                  v-model.trim="item.url"
                  class="source-url-input"
                  placeholder="https://example.com/plugins.json"/>
            </div>
            <div class="source-row-actions">
              <el-switch v-model="item.enabled" title="启用/禁用"/>
              <el-button size="small" text type="danger" icon="Delete" @click="removeRow(idx)"/>
            </div>
          </div>
        </div>
      </div>

      <div class="source-dialog-footer">
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" icon="Check" @click="save">
          保存并刷新
        </el-button>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {ElMessage} from "element-plus";
import * as http from "@/js/http.js";

const emit = defineEmits(['saved'])

const dialogVisible = ref(false)
const loading = ref(false)
const saving = ref(false)
const official = ref({name: '官方源', url: ''})
const customList = ref([])

const load = () => {
  loading.value = true
  http.pluginSources().then(res => {
    const data = res.data || {}
    official.value = data.official || {name: '官方源', url: ''}
    customList.value = Array.isArray(data.custom)
        ? data.custom.map(item => ({
          name: item.name || '',
          url: item.url || '',
          enabled: item.enabled !== false
        }))
        : []
  }).finally(() => {
    loading.value = false
  })
}

const addRow = () => {
  customList.value.push({
    name: '',
    url: '',
    enabled: true
  })
}

const removeRow = idx => {
  customList.value.splice(idx, 1)
}

const isHttpUrl = url => {
  try {
    const u = new URL(url)
    return (u.protocol === 'http:' || u.protocol === 'https:') && Boolean(u.hostname)
  } catch {
    return false
  }
}

const save = () => {
  for (let i = 0; i < customList.value.length; i++) {
    const row = customList.value[i]
    if (!row.name) {
      ElMessage.warning(`第 ${i + 1} 条源名称不能为空`)
      return
    }
    if (!isHttpUrl(row.url)) {
      ElMessage.warning(`第 ${i + 1} 条源地址必须为合法的 http/https 地址`)
      return
    }
  }

  saving.value = true
  http.savePluginSources(customList.value).then(res => {
    ElMessage.success(res.message || '保存成功')
    dialogVisible.value = false
    emit('saved')
  }).finally(() => {
    saving.value = false
  })
}

const show = () => {
  dialogVisible.value = true
  load()
}

defineExpose({show})
</script>

<style scoped>
.source-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.source-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.source-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.source-section-label {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.source-official-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.source-official-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.source-official-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.source-official-url {
  font-size: 12px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-empty {
  padding: 16px 12px;
  border-radius: 10px;
  border: 1px dashed var(--app-border);
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.source-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 280px;
  overflow-y: auto;
}

.source-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.source-row-inputs {
  flex: 1;
  min-width: 0;
  display: flex;
  gap: 8px;
}

.source-name-input {
  width: 150px;
  flex-shrink: 0;
}

.source-url-input {
  flex: 1;
  min-width: 0;
}

.source-row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.source-dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 6px;
}

.source-dialog-footer :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 640px) {
  .source-row {
    flex-direction: column;
    align-items: stretch;
  }

  .source-row-inputs {
    flex-direction: column;
  }

  .source-name-input {
    width: 100%;
  }

  .source-row-actions {
    justify-content: flex-end;
  }
}
</style>
