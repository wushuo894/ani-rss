<template>
  <ThemeDialogView ref="themeDialogRef" v-model="selectedTheme"/>

  <el-dialog
      v-model="jsDialogVisible"
      append-to-body
      align-center
      center
      destroy-on-close
      title="自定义 JavaScript"
      width="min(800px, calc(100vw - 24px))">
    <CodeEditorView
        v-if="jsDialogVisible"
        v-model="props.config['customJs']"
        language="javascript"
        filename="custom.js"
        height="390px"
        placeholder="// 输入自定义 JavaScript 代码"/>
    <div class="code-dialog-footer">
      <el-link type="primary" href="https://github.com/wushuo894/ani-rss-css" target="_blank">
        查看社区样式与脚本 →
      </el-link>
      <div class="code-dialog-actions">
        <span class="code-save-hint">修改后请点击页面右上角保存</span>
        <el-button type="primary" icon="Check" @click="jsDialogVisible = false">完成</el-button>
      </div>
    </div>
  </el-dialog>

  <el-dialog
      v-model="cssDialogVisible"
      append-to-body
      align-center
      center
      destroy-on-close
      title="自定义 CSS"
      width="min(800px, calc(100vw - 24px))">
    <CodeEditorView
        v-if="cssDialogVisible"
        v-model="props.config['customCss']"
        language="css"
        filename="custom.css"
        height="390px"
        placeholder="/* 输入自定义 CSS 样式 */"/>
    <div class="code-dialog-footer">
      <el-link type="primary" href="https://github.com/wushuo894/ani-rss-css" target="_blank">
        更多社区 CSS →
      </el-link>
      <div class="code-dialog-actions">
        <span class="code-save-hint">修改后请点击页面右上角保存</span>
        <el-button type="primary" icon="Check" @click="cssDialogVisible = false">完成</el-button>
      </div>
    </div>
  </el-dialog>

  <div class="page-settings">
    <section class="page-block">
      <div class="page-block-title">外观与主题</div>
      <div class="appearance-grid">
        <div class="page-field">
          <label class="page-field-label">配色模式</label>
          <div class="theme-mode-pills" role="radiogroup" aria-label="配色模式">
            <button
                v-for="mode in themeModes"
                :key="mode.value"
                type="button"
                class="theme-mode-pill"
                :class="{ 'is-active': store === mode.value }"
                @click="store = mode.value">
              <el-icon>
                <component :is="mode.icon"/>
              </el-icon>
              <span>{{ mode.label }}</span>
            </button>
          </div>
        </div>

        <div class="page-field">
          <label class="page-field-label">主题强调色</label>
          <div class="accent-row">
            <button
                v-for="swatch in quickSwatches"
                :key="swatch.value"
                type="button"
                class="accent-swatch"
                :class="{ 'is-active': color?.toLowerCase() === swatch.value.toLowerCase() }"
                :style="{ '--swatch': swatch.value }"
                :title="swatch.label"
                @click="pickColor(swatch.value)"/>
            <el-color-picker
                v-model="color"
                :predefine="predefineColors"
                @blur="colorChange(color)"
                @change="colorChange(color)"
                @active-change="colorChange"/>
          </div>
        </div>
      </div>

      <div class="online-theme-bar">
        <div class="online-theme-info">
          <span class="online-theme-icon">
            <el-icon><Brush/></el-icon>
          </span>
          <div class="online-theme-copy">
            <div class="online-theme-head">
              <span class="online-theme-title">在线主题</span>
              <span class="online-theme-current" :class="{ 'is-custom': Boolean(selectedTheme.url) }">
                {{ selectedTheme.name || '默认' }}
              </span>
              <a
                  v-if="selectedTheme.author"
                  class="online-theme-author"
                  :href="`https://github.com/${encodeURIComponent(selectedTheme.author)}`"
                  target="_blank"
                  rel="noopener noreferrer">
                @{{ selectedTheme.author }}
              </a>
              <span
                  v-for="tag in (selectedTheme.tags || []).slice(0, 3)"
                  :key="tag"
                  class="online-theme-tag">
                {{ tag }}
              </span>
            </div>
            <div class="online-theme-desc">
              {{
                selectedTheme.url ? (selectedTheme.description || selectedTheme.url) : '当前使用 ANI-RSS 默认外观，可选择在线社区主题一键切换'
              }}
            </div>
          </div>
        </div>
        <div class="online-theme-actions">
          <el-button v-if="selectedTheme.url" text size="small" @click="resetTheme">
            恢复默认
          </el-button>
          <el-button type="primary" plain size="small" @click="themeDialogRef?.show()">
            选择主题
          </el-button>
        </div>
      </div>
    </section>

    <section class="page-block">
      <div class="page-block-title">布局与显示</div>
      <div class="layout-grid">
        <div class="page-field">
          <label class="page-field-label">默认排序</label>
          <el-select v-model="props.config['sortType']" class="full-width">
            <el-option value="SCORE" label="评分"/>
            <el-option value="PINYIN" label="拼音"/>
            <el-option value="DOWNLOAD_TIME" label="更新时间"/>
          </el-select>
        </div>
        <div class="page-field">
          <label class="page-field-label">点击封面行为</label>
          <el-select v-model="coverClickAction" class="full-width">
            <el-option label="编辑订阅" value="edit"/>
            <el-option label="视频列表" value="playlist"/>
            <el-option label="编辑封面" value="cover"/>
          </el-select>
        </div>
        <div class="page-field">
          <label class="page-field-label">默认启动页</label>
          <el-select v-model="startupPage" class="full-width">
            <el-option label="首页" value="/home"/>
            <el-option label="订阅页" value="/subscriptions"/>
          </el-select>
        </div>
        <div class="page-field">
          <label class="page-field-label">最大内容宽度</label>
          <el-input-number v-model="maxContentWidth" :min="1200" class="full-width">
            <template #suffix>
              <span>px</span>
            </template>
          </el-input-number>
        </div>
        <div class="page-field">
          <label class="page-field-label">圣诞节雪花效果</label>
          <el-select v-model="snowEffect" class="full-width">
            <el-option label="自动（12/01 - 01/01）" value="auto"/>
            <el-option label="始终开启" value="on"/>
            <el-option label="关闭" value="off"/>
          </el-select>
        </div>
      </div>

      <div class="display-chips">
        <label class="display-chip" :class="{ 'is-checked': showScore }">
          <el-checkbox v-model="showScore" label="显示评分"/>
        </label>
        <label class="display-chip" :class="{ 'is-checked': showWeek }">
          <el-checkbox v-model="showWeek" label="按星期展示"/>
        </label>
        <label class="display-chip" :class="{ 'is-checked': showLastDownloadTime }">
          <el-checkbox v-model="showLastDownloadTime" label="显示更新时间"/>
        </label>
      </div>
    </section>

    <section class="page-block">
      <div class="page-block-title">高级定制</div>
      <div class="custom-cards-grid">
        <button type="button" class="custom-action-card" @click="jsDialogVisible = true">
          <span class="custom-card-icon is-js"><Js/></span>
          <div class="custom-card-copy">
            <div class="custom-card-title">
              <span>自定义 JavaScript</span>
              <span v-if="props.config['customJs']?.trim()" class="custom-configured-dot"/>
            </div>
            <div class="custom-card-desc">注入自定义页面脚本</div>
          </div>
        </button>

        <button type="button" class="custom-action-card" @click="cssDialogVisible = true">
          <span class="custom-card-icon is-css"><Css3Alt/></span>
          <div class="custom-card-copy">
            <div class="custom-card-title">
              <span>自定义 CSS</span>
              <span v-if="props.config['customCss']?.trim()" class="custom-configured-dot"/>
            </div>
            <div class="custom-card-desc">覆盖全局界面样式表</div>
          </div>
        </button>

        <UploadView class="custom-upload-wrap" url="api/webui/upload" :callback="callback" :extensions="['zip']">
          <div class="custom-action-card">
            <span class="custom-card-icon is-webui">
              <el-icon><Upload/></el-icon>
            </span>
            <div class="custom-card-copy">
              <div class="custom-card-title">上传 WebUI</div>
              <div class="custom-card-desc">选择第三方前端 .zip 包</div>
            </div>
          </div>
        </UploadView>
      </div>
    </section>
  </div>
</template>

<script setup>
import {computed, defineAsyncComponent, ref} from "vue";
import {Css3Alt, Desktop, Js, Moon, Sun} from "@vicons/fa";
import {Brush, Upload} from "@element-plus/icons-vue";
import {
  applyThemeUrl,
  color,
  colorChange,
  coverClickAction,
  maxContentWidth,
  showLastDownloadTime,
  showScore,
  showWeek,
  snowEffect,
  startupPage,
  store,
} from "@/js/global.js";
import {ElMessage} from "element-plus";
import UploadView from "@/view/custom/UploadView.vue";
import ThemeDialogView from "@/view/config/basic/ThemeDialogView.vue";

const CodeEditorView = defineAsyncComponent(() => import("@/view/custom/CodeEditorView.vue"))

const themeModes = [
  {label: '自动', value: 'auto', icon: Desktop},
  {label: '浅色', value: 'light', icon: Sun},
  {label: '深色', value: 'dark', icon: Moon}
]

const quickSwatches = [
  {label: '经典蓝', value: '#409eff'},
  {label: '珊瑚橙', value: '#e8662a'},
  {label: '翡翠绿', value: '#109D58'},
  {label: '青碧', value: '#2EC5B6'},
  {label: '紫罗兰', value: '#8b5cf6'},
  {label: '樱花粉', value: '#F0458B'}
]

const predefineColors = ref([
  '#409eff', '#109D58', '#BF3545', '#CB7574',
  '#9AAEC7', '#2EC5B6', '#1C1C1C', '#F7B1A9',
  '#B18874', '#E9BA86', '#F68F6C', '#F0458B',
  '#C35653', '#40494E', '#6F0000', '#8D3647',
  '#E6C5D0', '#2377B3', '#49312D', '#7C9AB6',
  '#A5B18D', '#E8662A', '#AB5D50'
])

const pickColor = value => {
  color.value = value
  colorChange(value)
}

const jsDialogVisible = ref(false)
const cssDialogVisible = ref(false)
const themeDialogRef = ref()

const defaultTheme = () => ({
  name: '默认',
  author: '',
  description: '',
  url: '',
  tags: [],
  t: 0
})

const selectedTheme = computed({
  get: () => props.config?.theme || defaultTheme(),
  set: value => {
    const nextTheme = value || defaultTheme()
    if (props.config) {
      props.config.theme = nextTheme
    }
    applyThemeUrl(nextTheme.url, nextTheme.t)
  }
})

const resetTheme = () => {
  selectedTheme.value = defaultTheme()
}

const callback = res => {
  const {code, message} = res
  if (code === 200) {
    ElMessage.success(message)
    return
  }
  ElMessage.error(message)
}

const props = defineProps(['config'])
</script>

<style scoped>
.page-settings {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.page-block {
  padding: 14px 16px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.page-block-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.appearance-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px 18px;
  align-items: start;
}

.layout-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.page-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.page-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.theme-mode-pills {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.theme-mode-pill {
  height: 30px;
  padding: 0 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.theme-mode-pill:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.theme-mode-pill.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.accent-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-height: 36px;
}

.accent-swatch {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  border: 2px solid transparent;
  background: var(--swatch);
  cursor: pointer;
  transition: transform 0.16s ease, box-shadow 0.16s ease;
}

.accent-swatch:hover {
  transform: scale(1.1);
}

.accent-swatch.is-active {
  box-shadow: 0 0 0 2px var(--el-bg-color-overlay), 0 0 0 4px var(--swatch);
}

.online-theme-bar {
  margin-top: 14px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.online-theme-info {
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 12px;
}

.online-theme-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.online-theme-copy {
  min-width: 0;
  flex: 1;
}

.online-theme-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.online-theme-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.online-theme-current {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color);
}

.online-theme-current.is-custom {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 15%, transparent);
}

.online-theme-author {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  text-decoration: none;
  transition: color 0.16s ease;
}

.online-theme-author:hover {
  color: var(--el-color-primary);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.online-theme-tag {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 6px;
  border-radius: 6px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.online-theme-desc {
  margin-top: 3px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.online-theme-actions {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.display-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.display-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.display-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.custom-cards-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.custom-upload-wrap {
  display: block;
  width: 100%;
}

.custom-action-card {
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

.custom-action-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.custom-card-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}

.custom-card-icon svg {
  width: 17px;
  height: 17px;
}

.custom-card-icon.is-js {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
}

.custom-card-icon.is-css {
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.14);
}

.custom-card-icon.is-webui {
  color: #a78bfa;
  background: rgba(167, 139, 250, 0.15);
}

.custom-card-copy {
  min-width: 0;
  flex: 1;
}

.custom-card-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.custom-configured-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #34d399;
}

.custom-card-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.code-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 14px;
}

.code-dialog-actions {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}

.code-save-hint {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

@media (max-width: 760px) {
  .appearance-grid,
  .layout-grid,
  .custom-cards-grid {
    grid-template-columns: 1fr;
  }

  .online-theme-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .online-theme-actions {
    justify-content: flex-end;
  }
}
</style>
