<template>
  <div class="code-editor-shell" :class="{ 'is-dark': isDark }" :style="{ '--editor-height': props.height }">
    <div class="code-editor-topbar">
      <div class="code-editor-meta">
        <span class="code-lang-pill" :class="props.language === 'css' ? 'is-css' : 'is-js'">
          {{ props.language === 'css' ? 'CSS' : 'JS' }}
        </span>
        <span class="code-filename">{{ props.filename || (props.language === 'css' ? 'custom.css' : 'custom.js') }}</span>
        <span class="code-stats">{{ stats.lines }} 行 · {{ stats.chars }} 字符</span>
      </div>

      <div class="code-editor-tools">
        <button
            type="button"
            class="code-tool-btn"
            :class="{ 'is-active': lineWrap }"
            title="切换自动换行"
            @click="lineWrap = !lineWrap">
          自动换行
        </button>
        <button
            type="button"
            class="code-tool-btn"
            :disabled="!props.modelValue"
            title="复制代码"
            @click="copyCode">
          <el-icon><DocumentCopy/></el-icon>
          <span>复制</span>
        </button>
        <button
            type="button"
            class="code-tool-btn is-danger"
            :disabled="!props.modelValue"
            title="清空内容"
            @click="clearCode">
          <el-icon><Delete/></el-icon>
          <span>清空</span>
        </button>
      </div>
    </div>

    <div ref="containerRef" class="code-editor-mount"/>

    <div class="code-editor-statusbar">
      <div class="status-left">
        <span>行 {{ cursor.line }}, 列 {{ cursor.col }}</span>
        <span class="status-dot">·</span>
        <span>{{ props.language === 'css' ? 'CSS' : 'JavaScript' }}</span>
      </div>
      <div class="status-right">
        <span>Tab 缩进</span>
        <span class="status-dot">·</span>
        <span>Ctrl+F 查找</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, ref, watch} from "vue";
import {useDark} from "@vueuse/core";
import {ElMessage} from "element-plus";
import {Delete, DocumentCopy} from "@element-plus/icons-vue";
import {basicSetup} from "codemirror";
import {Compartment, EditorState} from "@codemirror/state";
import {EditorView, keymap, placeholder as cmPlaceholder} from "@codemirror/view";
import {indentWithTab} from "@codemirror/commands";
import {javascript} from "@codemirror/lang-javascript";
import {css} from "@codemirror/lang-css";
import {oneDark} from "@codemirror/theme-one-dark";

const props = defineProps({
  modelValue: {
    type: String,
    default: ''
  },
  language: {
    type: String,
    default: 'javascript'
  },
  filename: {
    type: String,
    default: ''
  },
  placeholder: {
    type: String,
    default: ''
  },
  height: {
    type: String,
    default: '380px'
  }
})

const emit = defineEmits(['update:modelValue'])

const isDark = useDark()
const containerRef = ref(null)
const lineWrap = ref(false)
const cursor = ref({line: 1, col: 1})

const stats = computed(() => {
  const text = props.modelValue || ''
  return {
    lines: text ? text.split('\n').length : 1,
    chars: text.length
  }
})

let view = null
const themeCompartment = new Compartment()
const languageCompartment = new Compartment()
const wrapCompartment = new Compartment()

const getLanguageExtension = (lang) => {
  return lang === 'css' ? css() : javascript()
}

const getThemeExtension = (dark) => {
  return dark ? oneDark : []
}

const getWrapExtension = (enabled) => {
  return enabled ? EditorView.lineWrapping : []
}

const customEditorTheme = EditorView.theme({
  '&': {
    height: '100%',
    fontSize: '13px',
    fontFamily: '"SFMono-Regular", "JetBrains Mono", Consolas, "Liberation Mono", Menlo, monospace',
    backgroundColor: 'transparent !important'
  },
  '.cm-scroller': {
    overflow: 'auto',
    lineHeight: '1.65',
    fontFamily: 'inherit'
  },
  '.cm-content': {
    padding: '12px 0'
  },
  '.cm-line': {
    padding: '0 14px 0 10px'
  },
  '.cm-gutters': {
    borderRight: '1px solid var(--app-border)',
    backgroundColor: 'transparent !important',
    color: 'var(--el-text-color-placeholder)',
    userSelect: 'none'
  },
  '.cm-lineNumbers .cm-gutterElement': {
    padding: '0 10px 0 12px',
    minWidth: '38px',
    fontSize: '12px'
  },
  '.cm-activeLine': {
    backgroundColor: 'color-mix(in srgb, var(--el-color-primary) 7%, transparent) !important'
  },
  '.cm-activeLineGutter': {
    backgroundColor: 'color-mix(in srgb, var(--el-color-primary) 10%, transparent) !important',
    color: 'var(--el-text-color-regular)'
  },
  '.cm-selectionBackground, &.cm-focused .cm-selectionBackground': {
    backgroundColor: 'color-mix(in srgb, var(--el-color-primary) 26%, transparent) !important'
  },
  '.cm-cursor': {
    borderLeftColor: 'var(--el-color-primary)'
  },
  '.cm-placeholder': {
    color: 'var(--el-text-color-placeholder)',
    fontStyle: 'italic'
  },
  '&.cm-focused': {
    outline: 'none'
  }
})

const updateCursor = (state) => {
  const head = state.selection.main.head
  const line = state.doc.lineAt(head)
  cursor.value = {
    line: line.number,
    col: head - line.from + 1
  }
}

const copyCode = async () => {
  const text = props.modelValue || ''
  if (!text) {
    return
  }
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制代码')
  } catch {
    const textarea = document.createElement('textarea')
    textarea.value = text
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
    ElMessage.success('已复制代码')
  }
}

const clearCode = () => {
  emit('update:modelValue', '')
}

onMounted(() => {
  if (!containerRef.value) {
    return
  }

  const state = EditorState.create({
    doc: props.modelValue || '',
    extensions: [
      basicSetup,
      keymap.of([indentWithTab]),
      themeCompartment.of(getThemeExtension(isDark.value)),
      customEditorTheme,
      props.placeholder ? cmPlaceholder(props.placeholder) : [],
      languageCompartment.of(getLanguageExtension(props.language)),
      wrapCompartment.of(getWrapExtension(lineWrap.value)),
      EditorView.updateListener.of((update) => {
        if (update.docChanged) {
          emit('update:modelValue', update.state.doc.toString())
        }
        if (update.selectionSet || update.docChanged) {
          updateCursor(update.state)
        }
      })
    ]
  })

  view = new EditorView({
    state,
    parent: containerRef.value
  })
  updateCursor(view.state)
})

watch(() => props.modelValue, (next) => {
  if (!view) {
    return
  }
  const value = next || ''
  const current = view.state.doc.toString()
  if (value !== current) {
    view.dispatch({
      changes: {from: 0, to: current.length, insert: value}
    })
  }
})

watch(isDark, (dark) => {
  if (!view) {
    return
  }
  view.dispatch({
    effects: themeCompartment.reconfigure(getThemeExtension(dark))
  })
})

watch(() => props.language, (lang) => {
  if (!view) {
    return
  }
  view.dispatch({
    effects: languageCompartment.reconfigure(getLanguageExtension(lang))
  })
})

watch(lineWrap, (enabled) => {
  if (!view) {
    return
  }
  view.dispatch({
    effects: wrapCompartment.reconfigure(getWrapExtension(enabled))
  })
})

onBeforeUnmount(() => {
  view?.destroy()
  view = null
})
</script>

<style scoped>
.code-editor-shell {
  width: 100%;
  display: flex;
  flex-direction: column;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: #f8fafc;
  overflow: hidden;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}

.code-editor-shell.is-dark {
  background: #0d1118;
}

.code-editor-shell:focus-within {
  border-color: color-mix(in srgb, var(--el-color-primary) 55%, var(--app-border));
  box-shadow: 0 0 0 2px color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.code-editor-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 12px;
  border-bottom: 1px solid var(--app-border);
  background: var(--app-surface);
}

.code-editor-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.code-lang-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.03em;
}

.code-lang-pill.is-css {
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.14);
}

.code-lang-pill.is-js {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
}

.code-filename {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.code-stats {
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.code-editor-tools {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.code-tool-btn {
  height: 24px;
  padding: 0 8px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border-radius: 7px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 11px;
  font-weight: 550;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease, color 0.15s ease, opacity 0.15s ease;
}

.code-tool-btn:hover:not(:disabled) {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
  color: var(--el-text-color-primary);
}

.code-tool-btn.is-active {
  color: var(--el-color-primary);
  border-color: color-mix(in srgb, var(--el-color-primary) 34%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
}

.code-tool-btn.is-danger:hover:not(:disabled) {
  color: var(--el-color-danger);
  border-color: rgba(245, 108, 108, 0.35);
  background: rgba(245, 108, 108, 0.1);
}

.code-tool-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.code-editor-mount {
  width: 100%;
  height: var(--editor-height, 380px);
}

.code-editor-statusbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 6px 12px;
  border-top: 1px solid var(--app-border);
  background: var(--app-surface);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.status-left,
.status-right {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.status-dot {
  opacity: 0.5;
}
</style>
