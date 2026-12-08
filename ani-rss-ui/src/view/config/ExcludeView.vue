<template>
  <el-dialog
      title="添加正则规则"
      v-if="add"
      v-model:model-value="add"
      append-to-body
      center
      align-center
      width="min(460px, calc(100vw - 32px))">
    <div class="exclude-dialog-body">
      <div class="dialog-field">
        <div class="dialog-field-header">
          <label class="dialog-field-label">限定字幕组</label>
          <span class="dialog-field-badge">可选</span>
        </div>
        <el-input
            v-model.trim="subgroup"
            placeholder="留空则匹配所有字幕组"
            clearable
            @keydown.enter="addExclude"/>
      </div>

      <div class="dialog-field">
        <div class="dialog-field-header">
          <label class="dialog-field-label">正则表达式</label>
          <span class="dialog-field-badge is-required">必填</span>
        </div>
        <el-input
            v-model.trim="exclude"
            class="dialog-mono-input"
            placeholder="如 720、简、\d-\d"
            clearable
            @keydown.enter="addExclude"/>
        <div v-if="regexError" class="dialog-regex-error">
          正则语法有误：{{ regexError }}
        </div>
      </div>

      <div class="dialog-presets">
        <span class="dialog-presets-label">常用示例</span>
        <div class="dialog-presets-list">
          <button
              v-for="preset in regexPresets"
              :key="preset.value"
              type="button"
              class="dialog-preset-chip"
              @click="exclude = preset.value">
            {{ preset.label }}
          </button>
        </div>
      </div>

      <div v-if="exclude" class="dialog-preview-box">
        <span class="dialog-preview-label">规则预览</span>
        <div class="exclude-pill is-preview">
          <span class="exclude-pill-body">
            <span v-if="subgroup" class="exclude-pill-subgroup">{{ subgroup }}</span>
            <code class="exclude-pill-pattern">{{ exclude }}</code>
          </span>
        </div>
      </div>
    </div>
    <template #footer>
      <div class="exclude-dialog-footer">
        <el-link
            class="exclude-link"
            type="primary"
            href="https://www.runoob.com/regexp/regexp-syntax.html"
            target="_blank">
          正则语法参考 →
        </el-link>
        <div class="exclude-dialog-actions">
          <el-button bg text @click="add = false">取消</el-button>
          <el-button
              type="primary"
              icon="Plus"
              :disabled="!exclude || Boolean(regexError)"
              @click="addExclude">
            添加规则
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>

  <div class="exclude-view full-width" :class="{ 'is-standalone': props.showText }">
    <div v-if="props.showText" class="exclude-header">
      <div class="exclude-header-copy">
        <div class="exclude-title-row">
          <h3>全局排除规则</h3>
          <span class="exclude-count">{{ props.exclude.length }} 条</span>
        </div>
        <p class="exclude-desc">
          匹配到的资源标题将被自动跳过，支持
          <el-link
              class="exclude-link"
              type="primary"
              href="https://www.runoob.com/regexp/regexp-syntax.html"
              target="_blank">
            正则表达式
          </el-link>
          （也支持 <code>&#123;&#123;字幕组&#125;&#125;:规则</code> 按字幕组限定）
        </p>
      </div>
      <div class="exclude-header-actions">
        <el-button
            v-if="props.exclude.length"
            size="small"
            type="danger"
            plain
            icon="Delete"
            @click="clearAll">
          清空
        </el-button>
        <el-button
            size="small"
            type="primary"
            icon="Plus"
            @click="add = true">
          添加规则
        </el-button>
      </div>
    </div>

    <div class="exclude-panel" :class="{ 'is-empty': !props.exclude.length }">
      <div v-if="!props.exclude.length && props.showText" class="exclude-empty">
        <span class="exclude-empty-text">暂无全局排除规则</span>
        <span class="exclude-empty-sub">点击右上角「添加规则」，或在下方快速添加常用正则</span>
      </div>
      <div v-else class="tags-content">
        <span v-if="!props.exclude.length" class="exclude-inline-empty">无</span>
        <div
            v-for="tag in props.exclude"
            :key="tag"
            class="exclude-pill">
          <el-tooltip :content="tag" placement="top">
            <span class="exclude-pill-body">
              <span v-if="parseRule(tag).subgroup" class="exclude-pill-subgroup">
                {{ parseRule(tag).subgroup }}
              </span>
              <code class="exclude-pill-pattern">{{ parseRule(tag).pattern }}</code>
            </span>
          </el-tooltip>
          <button
              type="button"
              class="exclude-pill-close"
              aria-label="删除规则"
              @click="handleClose(tag)">
            ×
          </button>
        </div>
        <template v-if="!props.showText">
          <el-button
              bg
              icon="Plus"
              size="small"
              text
              @click="add = true"/>
          <el-button
              v-if="props.exclude.length"
              bg
              icon="Delete"
              size="small"
              class="exclude-delete-button"
              text
              type="danger"
              @click="clearAll"/>
        </template>
      </div>
    </div>

    <div v-if="props.showText" class="exclude-quick-bar">
      <el-input
          v-model.trim="quickInput"
          placeholder="快速输入正则表达式，回车添加（如 720、简、\d-\d）"
          clearable
          @keydown.enter="addQuickExclude"/>
      <el-button :disabled="!quickInput" icon="Plus" @click="addQuickExclude">
        快速添加
      </el-button>
    </div>

    <div v-if="props.importExclude" class="flex exclude-footer">
      <el-button
          bg
          text
          size="small"
          @click="importExclude"
          :disabled="disabledImportExclude"
          :loading="importExcludeLoading"
          icon="Download">
        导入全局排除
      </el-button>
    </div>
  </div>
</template>

<script setup>
import {computed, ref} from "vue";
import {ElMessage} from "element-plus";
import {config} from "@/js/http.js";

const handleClose = (tag) => {
  const idx = props.exclude.indexOf(tag)
  if (idx > -1) {
    props.exclude.splice(idx, 1)
  }
}

const clearAll = () => {
  props.exclude.length = 0
}

const parseRule = (tag) => {
  const match = String(tag || '').match(/^\{\{(.+?)\}\}:(.*)$/)
  if (match) {
    return {subgroup: match[1], pattern: match[2]}
  }
  return {subgroup: '', pattern: tag}
}

const add = ref(false)
const quickInput = ref('')

const importExcludeLoading = ref(false)
const disabledImportExclude = ref(false)

const importExclude = () => {
  importExcludeLoading.value = true
  config()
      .then(res => {
        disabledImportExclude.value = true
        for (let it of res.data.exclude) {
          if (props.exclude.indexOf(it) > -1) {
            continue
          }
          props.exclude.push(it)
        }
      })
      .finally(() => {
        importExcludeLoading.value = false
      })
}

const subgroup = ref('')
const exclude = ref('')

const regexPresets = [
  {label: '720p', value: '720'},
  {label: '繁日 / 繁体', value: '(繁|CHT|BIG5)'},
  {label: '简中', value: '(简|CHS)'},
  {label: '合集区间', value: '\\d+-\\d+'},
  {label: 'HEVC', value: '(HEVC|x265)'},
  {label: '预告 / PV', value: '(PV|CM|预告)'}
]

const regexError = computed(() => {
  if (!exclude.value) {
    return ''
  }
  try {
    new RegExp(exclude.value)
    return ''
  } catch (e) {
    return e?.message || '无效的正则表达式'
  }
})

const addExclude = () => {
  if (!exclude.value) {
    ElMessage.error('正则为空')
    return
  }
  if (regexError.value) {
    ElMessage.error('正则表达式语法有误')
    return
  }
  const value = subgroup.value ? `{{${subgroup.value}}}:${exclude.value}` : exclude.value
  if (props.exclude.includes(value)) {
    ElMessage.warning('该规则已存在')
    return
  }
  props.exclude.push(value)
  subgroup.value = ''
  exclude.value = ''
  add.value = false
}

const addQuickExclude = () => {
  if (!quickInput.value) {
    return
  }
  if (props.exclude.includes(quickInput.value)) {
    ElMessage.warning('该规则已存在')
    return
  }
  props.exclude.push(quickInput.value)
  quickInput.value = ''
}

const props = defineProps({
  exclude: Array,
  importExclude: Boolean,
  showText: Boolean
})
</script>

<style scoped>
.exclude-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-top: 2px;
}

.dialog-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.dialog-field-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.dialog-field-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.dialog-field-badge {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.dialog-field-badge.is-required {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.dialog-mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.dialog-regex-error {
  font-size: 11px;
  color: var(--el-color-danger);
  line-height: 1.4;
}

.dialog-presets {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.dialog-presets-label {
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.dialog-presets-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.dialog-preset-chip {
  height: 24px;
  padding: 0 9px;
  border-radius: 7px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 11px;
  font-weight: 550;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease, color 0.15s ease;
}

.dialog-preset-chip:hover {
  border-color: color-mix(in srgb, var(--el-color-primary) 38%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
  color: var(--el-color-primary);
}

.dialog-preview-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px dashed var(--app-border);
  background: var(--el-fill-color-lighter);
}

.dialog-preview-label {
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.exclude-pill.is-preview {
  padding-right: 10px;
}

.exclude-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.exclude-dialog-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.exclude-dialog-actions .el-button {
  margin-left: 0;
}

.exclude-view.is-standalone {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.exclude-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--app-border);
}

.exclude-header-copy {
  min-width: 0;
  flex: 1;
}

.exclude-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.exclude-title-row h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.4;
}

.exclude-count {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.exclude-desc {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}

.exclude-desc code {
  padding: 1px 5px;
  border-radius: 5px;
  font-size: 11px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  background: var(--el-fill-color-light);
  color: var(--el-text-color-regular);
}

.exclude-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.exclude-header-actions .el-button {
  margin-left: 0;
}

.is-standalone .exclude-panel {
  min-height: 68px;
  padding: 14px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.exclude-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 10px 0;
  text-align: center;
}

.exclude-empty-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.exclude-empty-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.exclude-inline-empty {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 8px;
  border-radius: 7px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.tags-content {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;

  .el-button {
    margin: 0;
  }
}

.exclude-pill {
  max-width: 100%;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 28px;
  padding: 0 6px 0 10px;
  border-radius: 8px;
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 11%, transparent);
  color: var(--el-color-primary);
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.exclude-pill:hover {
  border-color: color-mix(in srgb, var(--el-color-primary) 46%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 16%, transparent);
}

.exclude-pill-body {
  min-width: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  overflow: hidden;
}

.exclude-pill-subgroup {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 6px;
  border-radius: 5px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
  color: var(--el-text-color-regular);
  background: var(--app-surface-strong);
  border: 1px solid var(--app-border);
}

.exclude-pill-pattern {
  max-width: 280px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
}

.exclude-pill-close {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 5px;
  background: transparent;
  color: inherit;
  opacity: 0.72;
  font-size: 14px;
  line-height: 1;
  cursor: pointer;
  transition: background-color 0.14s ease, opacity 0.14s ease;
}

.exclude-pill-close:hover {
  opacity: 1;
  background: color-mix(in srgb, var(--el-color-primary) 22%, transparent);
}

.exclude-quick-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}

.exclude-footer {
  margin-top: 6px;
  width: 100%;
  justify-content: space-between;
}

.exclude-link {
  font-size: 12px;
}

@media (max-width: 700px) {
  .exclude-header {
    flex-direction: column;
    align-items: stretch;
  }

  .exclude-header-actions {
    justify-content: flex-end;
  }

  .exclude-quick-bar {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
