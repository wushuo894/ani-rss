<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      destroy-on-close
      title="管理插件源"
      width="min(620px, calc(100vw - 24px))"
      @closed="handleClosed">
    <div v-loading="loading" class="source-dialog-body">
      <div class="source-section">
        <div class="source-section-label">内置源</div>
        <div class="source-card is-official">
          <div class="source-card-main">
            <div class="source-card-title">
              <span>{{ official.name }}</span>
              <el-tag size="small" type="success" effect="plain">内置</el-tag>
            </div>
            <div class="source-card-url" :title="official.url">{{ official.url }}</div>
          </div>
        </div>
      </div>

      <div class="source-section">
        <div class="source-section-head">
          <span class="source-section-label">第三方自定义源（{{ customList.length }}）</span>
          <el-button size="small" type="primary" plain icon="Plus" :disabled="saving" @click="openAdd">
            添加源
          </el-button>
        </div>

        <div v-if="!customList.length" class="source-empty">
          暂未添加第三方插件源，点击右上角「添加源」即可添加。
        </div>

        <div v-else class="source-list">
          <div
              v-for="(item, idx) in customList"
              :key="item.url + '#' + idx"
              class="source-card"
              :class="{ 'is-disabled': !item.enabled }">
            <div class="source-card-main">
              <div class="source-card-title">
                <span class="source-card-name" :title="item.name">{{ item.name }}</span>
                <el-tag
                    size="small"
                    :type="item.enabled ? 'success' : 'info'"
                    effect="plain">
                  {{ item.enabled ? '已启用' : '已禁用' }}
                </el-tag>
              </div>
              <div class="source-card-url" :title="item.url">{{ item.url }}</div>
            </div>
            <div class="source-card-actions">
              <el-button
                  size="small"
                  text
                  icon="Edit"
                  :disabled="saving"
                  title="编辑"
                  @click="openEdit(idx)"/>
              <el-button
                  size="small"
                  text
                  type="danger"
                  icon="Delete"
                  :disabled="saving"
                  title="删除"
                  @click="removeRow(idx)"/>
            </div>
          </div>
        </div>
      </div>
    </div>
  </el-dialog>

  <el-dialog
      v-model="editorVisible"
      append-to-body
      align-center
      center
      destroy-on-close
      :title="editingIndex === -1 ? '添加插件源' : '编辑插件源'"
      width="min(460px, calc(100vw - 24px))">
    <el-form label-position="top" @submit.prevent="submitEditor">
      <el-form-item label="源名称">
        <el-input
            ref="nameInputRef"
            v-model.trim="form.name"
            maxlength="32"
            show-word-limit
            placeholder="例如：社区插件源"/>
      </el-form-item>
      <el-form-item label="源地址">
        <el-input
            v-model.trim="form.url"
            placeholder="https://example.com/plugins.json"
            @keyup.enter="submitEditor"/>
      </el-form-item>
      <div class="editor-switch-row">
        <span class="editor-switch-label">启用该插件源</span>
        <el-switch v-model="form.enabled"/>
      </div>
    </el-form>
    <div class="editor-footer">
      <el-button @click="editorVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" icon="Check" @click="submitEditor">
        保存
      </el-button>
    </div>
  </el-dialog>
</template>

<script setup>
import {nextTick, ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import * as http from "@/js/http.js";

const emit = defineEmits(['saved'])

const dialogVisible = ref(false)
const loading = ref(false)
const saving = ref(false)
const dirty = ref(false)
const official = ref({name: '官方源', url: ''})
const customList = ref([])

const editorVisible = ref(false)
const editingIndex = ref(-1)
const nameInputRef = ref(null)
const form = ref({name: '', url: '', enabled: true})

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

const isHttpUrl = url => {
  try {
    const u = new URL(url)
    return (u.protocol === 'http:' || u.protocol === 'https:') && Boolean(u.hostname)
  } catch {
    return false
  }
}

const persist = (nextList, successMsg) => {
  saving.value = true
  return http.savePluginSources(nextList).then(res => {
    customList.value = nextList
    dirty.value = true
    ElMessage.success(successMsg || res.message || '保存成功')
    return true
  }).catch(() => false).finally(() => {
    saving.value = false
  })
}

const openAdd = () => {
  editingIndex.value = -1
  form.value = {name: '', url: '', enabled: true}
  editorVisible.value = true
  nextTick(() => nameInputRef.value?.focus())
}

const openEdit = idx => {
  const item = customList.value[idx]
  editingIndex.value = idx
  form.value = {name: item.name, url: item.url, enabled: item.enabled}
  editorVisible.value = true
  nextTick(() => nameInputRef.value?.focus())
}

const submitEditor = async () => {
  const name = form.value.name.trim()
  const url = form.value.url.trim()
  if (!name) {
    ElMessage.warning('源名称不能为空')
    return
  }
  if (!isHttpUrl(url)) {
    ElMessage.warning('源地址必须为合法的 http/https 地址')
    return
  }
  const lowerUrl = url.toLowerCase()
  if (official.value.url && lowerUrl === official.value.url.trim().toLowerCase()) {
    ElMessage.warning('第三方插件源不能与官方源地址重复')
    return
  }
  const duplicated = customList.value.some(
      (item, idx) => idx !== editingIndex.value && item.url.trim().toLowerCase() === lowerUrl
  )
  if (duplicated) {
    ElMessage.warning('该插件源地址已存在')
    return
  }

  const nextList = customList.value.map(item => ({...item}))
  const record = {name, url, enabled: form.value.enabled}
  if (editingIndex.value === -1) {
    nextList.push(record)
  } else {
    nextList[editingIndex.value] = record
  }

  const ok = await persist(nextList, editingIndex.value === -1 ? '已添加插件源' : '已更新插件源')
  if (ok) {
    editorVisible.value = false
  }
}

const removeRow = idx => {
  const target = customList.value[idx]
  ElMessageBox.confirm(
      `确定删除第三方插件源「${target.name}」吗？`,
      '删除插件源',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
  ).then(() => {
    const nextList = customList.value.filter((_, i) => i !== idx)
    return persist(nextList, '已删除插件源')
  }).catch(() => {})
}

const handleClosed = () => {
  if (dirty.value) {
    dirty.value = false
    emit('saved')
  }
}

const show = () => {
  dirty.value = false
  dialogVisible.value = true
  load()
}

defineExpose({show})
</script>

<style scoped>
.source-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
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

.source-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 320px;
  overflow-y: auto;
}

.source-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  transition: opacity 0.18s ease, border-color 0.18s ease;
}

.source-card.is-official {
  background: var(--el-fill-color-lighter);
}

.source-card.is-disabled {
  opacity: 0.65;
}

.source-card-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.source-card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.source-card-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-card-url {
  font-size: 12px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-card-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.source-card-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.source-empty {
  padding: 20px 12px;
  border-radius: 10px;
  border: 1px dashed var(--app-border);
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.editor-switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 0 8px;
}

.editor-switch-label {
  font-size: 13.5px;
  color: var(--el-text-color-primary);
}

.editor-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 12px;
}

.editor-footer :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 640px) {
  .source-card {
    flex-direction: column;
    align-items: stretch;
  }

  .source-card-actions {
    justify-content: flex-end;
  }
}
</style>
