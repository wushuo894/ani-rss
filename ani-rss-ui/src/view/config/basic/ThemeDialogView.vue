<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      destroy-on-close
      title="在线主题"
      width="min(780px, calc(100vw - 24px))">
    <div class="theme-dialog-body">
      <div class="theme-toolbar">
        <el-input
            v-model="keyword"
            class="theme-search"
            clearable
            placeholder="搜索主题名称、作者、描述或标签…"
            prefix-icon="Search"/>
        <el-select
            v-model="sortMode"
            class="theme-sort-select"
            aria-label="主题排序方式">
          <template #prefix>
            <el-icon><Sort/></el-icon>
          </template>
          <el-option label="默认" value="default"/>
          <el-option label="名称" value="name"/>
        </el-select>
        <el-button
            :loading="refreshing"
            :disabled="loading"
            icon="Refresh"
            class="theme-refresh-btn"
            @click="loadThemes(true)">
          刷新列表
        </el-button>
      </div>

      <div v-if="tags.length" class="theme-tag-pills" role="tablist" aria-label="主题标签筛选">
        <button
            type="button"
            class="theme-tag-pill"
            :class="{ 'is-active': selectedTag === '' }"
            @click="selectedTag = ''">
          <span>全部</span>
          <span class="theme-tag-count">{{ totalThemeCount }}</span>
        </button>
        <button
            v-for="tag in tags"
            :key="tag"
            type="button"
            class="theme-tag-pill"
            :class="{ 'is-active': selectedTag === tag }"
            @click="selectedTag = tag">
          <span>{{ tag }}</span>
          <span class="theme-tag-count">{{ tagCounts[tag] || 0 }}</span>
        </button>
      </div>

      <div v-if="loading" class="theme-grid theme-skeleton-grid" aria-busy="true" aria-label="正在加载在线主题">
        <div v-for="idx in 6" :key="idx" class="theme-card is-skeleton">
          <div class="theme-skel-head">
            <div class="theme-skel-line is-title"/>
            <div class="theme-skel-badge"/>
          </div>
          <div class="theme-skel-line is-desc"/>
          <div class="theme-skel-line is-desc-short"/>
          <div class="theme-skel-tags">
            <div class="theme-skel-tag"/>
            <div class="theme-skel-tag"/>
          </div>
        </div>
      </div>

      <el-scrollbar v-else max-height="54vh" class="theme-scrollbar">
        <div v-if="!filteredThemes.length" class="theme-empty">
          <div class="theme-empty-title">没有找到匹配的主题</div>
          <div class="theme-empty-desc">尝试切换标签、清空搜索词或刷新在线列表</div>
        </div>
        <div v-else class="theme-grid">
          <button
              v-for="item in filteredThemes"
              :key="item.url || '__default__'"
              type="button"
              class="theme-card"
              :class="{ 'is-selected': isSelected(item) }"
              @click="selectTheme(item)">
            <div class="theme-card-head">
              <span class="theme-card-name">{{ item.name }}</span>
              <span v-if="isSelected(item)" class="theme-selected-pill">
                <el-icon><Check/></el-icon>
                <span>当前使用</span>
              </span>
            </div>
            <p class="theme-card-desc">{{ item.description || '暂无描述' }}</p>
            <div v-if="item.tags?.length || item.author" class="theme-card-foot">
              <div v-if="item.tags?.length" class="theme-card-tags">
                <span v-for="tag in item.tags" :key="tag" class="theme-card-tag">{{ tag }}</span>
              </div>
              <a
                  v-if="item.author"
                  class="theme-card-author"
                  :href="`https://github.com/${encodeURIComponent(item.author)}`"
                  target="_blank"
                  rel="noopener noreferrer"
                  @click.stop>
                @{{ item.author }}
              </a>
            </div>
          </button>
        </div>
      </el-scrollbar>

      <div class="theme-dialog-footer">
        <el-link type="primary" href="https://github.com/wushuo894/ani-rss-themes" target="_blank">
          浏览社区主题仓库 →
        </el-link>
        <div class="theme-dialog-actions">
          <span class="theme-save-hint">选择后立即生效，点击页面右上角保存以持久化</span>
          <el-button type="primary" icon="Check" @click="dialogVisible = false">完成</el-button>
        </div>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from "vue";
import {Check, Sort} from "@element-plus/icons-vue";
import {ElMessage} from "element-plus";
import * as http from "@/js/http.js";

const DEFAULT_THEME = {
  name: '默认',
  author: '',
  description: '使用 ANI-RSS 原生内置样式',
  url: '',
  tags: []
}

const props = defineProps({
  modelValue: {
    type: Object,
    default: () => ({
      name: '默认',
      author: '',
      description: '',
      url: '',
      tags: [],
      t: 0
    })
  }
})
const emit = defineEmits(['update:modelValue'])

const dialogVisible = ref(false)
const loading = ref(false)
const refreshing = ref(false)
const loaded = ref(false)
const THEME_SORT_KEY = 'ani-rss-theme-sort'
const keyword = ref('')
const selectedTag = ref('')
const sortMode = ref(localStorage.getItem(THEME_SORT_KEY) === 'name' ? 'name' : 'default')
const tags = ref([])
const themeList = ref([])

watch(sortMode, val => {
  try {
    localStorage.setItem(THEME_SORT_KEY, val)
  } catch (_) {
  }
})

const currentUrl = computed(() => props.modelValue?.url || '')

const totalThemeCount = computed(() => themeList.value.length + 1)

const tagCounts = computed(() => {
  const counts = {}
  for (const item of themeList.value) {
    for (const tag of (item.tags || [])) {
      counts[tag] = (counts[tag] || 0) + 1
    }
  }
  return counts
})

const isSelected = item => (item.url || '') === currentUrl.value

const filteredThemes = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  const tag = selectedTag.value
  const all = [DEFAULT_THEME, ...themeList.value]

  const result = all.filter(item => {
    const isDefault = !item.url
    if (tag && !isDefault && !(item.tags || []).includes(tag)) {
      return false
    }
    if (tag && isDefault) {
      return false
    }
    if (!kw) {
      return true
    }
    const haystack = [
      item.name || '',
      item.author || '',
      item.description || '',
      ...(item.tags || [])
    ].join(' ').toLowerCase()
    return haystack.includes(kw)
  })

  if (sortMode.value !== 'name') {
    return result
  }

  // 按名称排序时保持内置“默认”主题置顶，其余主题按中英文自然顺序排列
  return [...result].sort((a, b) => {
    const aDefault = !a.url
    const bDefault = !b.url
    if (aDefault !== bDefault) {
      return aDefault ? -1 : 1
    }
    return String(a.name || '').localeCompare(String(b.name || ''), 'zh-CN', {
      numeric: true,
      sensitivity: 'base'
    })
  })
})

const loadThemes = async (refresh = false) => {
  if (refresh) {
    refreshing.value = true
  } else {
    loading.value = true
  }
  try {
    const res = await http.themes(refresh)
    const data = res.data || {}
    tags.value = Array.isArray(data.tags) ? data.tags : []
    themeList.value = Array.isArray(data.themes) ? data.themes : []
    loaded.value = true
    if (refresh) {
      ElMessage.success('已刷新主题列表')
    }
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

const selectTheme = item => {
  emit('update:modelValue', {
    name: item.name || '默认',
    author: item.url ? (item.author || '') : '',
    description: item.url ? (item.description || '') : '',
    url: item.url || '',
    tags: Array.isArray(item.tags) ? [...item.tags] : [],
    t: item.url ? Date.now() : 0
  })
}

const show = () => {
  dialogVisible.value = true
  if (!loaded.value && !loading.value) {
    loadThemes(false)
  }
}

defineExpose({
  show
})
</script>

<style scoped>
.theme-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.theme-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
}

.theme-search {
  flex: 1;
  min-width: 0;
}

.theme-sort-select {
  width: 108px;
  flex-shrink: 0;
}

.theme-refresh-btn {
  flex-shrink: 0;
}

.theme-tag-pills {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.theme-tag-pill {
  height: 26px;
  padding: 0 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.theme-tag-count {
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  opacity: 0.72;
}

.theme-tag-pill.is-active .theme-tag-count {
  opacity: 0.92;
}

.theme-tag-pill:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.theme-tag-pill.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}

.theme-scrollbar :deep(.el-scrollbar__view) {
  padding: 2px 4px 2px 2px;
}

.theme-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.theme-card {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
  padding: 13px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  text-align: left;
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease, background-color 0.16s ease, box-shadow 0.16s ease;
}

.theme-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.theme-card.is-selected {
  border-color: color-mix(in srgb, var(--el-color-primary) 55%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, var(--el-fill-color-lighter));
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--el-color-primary) 22%, transparent) inset;
}

.theme-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.theme-card-name {
  min-width: 0;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.theme-selected-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  height: 20px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 16%, transparent);
}

.theme-card-desc {
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.theme-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
}

.theme-card-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  min-width: 0;
}

.theme-card-author {
  flex-shrink: 0;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
  text-decoration: none;
  transition: color 0.16s ease;
}

.theme-card-author:hover {
  color: var(--el-color-primary);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.theme-card-tag {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 11px;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color);
}

.theme-empty {
  min-height: 180px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  text-align: center;
}

.theme-empty-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.theme-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.theme-card.is-skeleton {
  cursor: default;
  pointer-events: none;
}

.theme-skel-head,
.theme-skel-tags {
  display: flex;
  align-items: center;
  gap: 6px;
}

.theme-skel-head {
  justify-content: space-between;
}

.theme-skel-line,
.theme-skel-badge,
.theme-skel-tag {
  border-radius: 6px;
  background: linear-gradient(
      90deg,
      var(--el-fill-color) 25%,
      var(--el-fill-color-light) 50%,
      var(--el-fill-color) 75%
  );
  background-size: 220% 100%;
  animation: theme-shimmer 1.35s ease-in-out infinite;
}

.theme-skel-line.is-title {
  width: 48%;
  height: 15px;
}

.theme-skel-badge {
  width: 58px;
  height: 18px;
  border-radius: 999px;
}

.theme-skel-line.is-desc {
  width: 92%;
  height: 12px;
}

.theme-skel-line.is-desc-short {
  width: 66%;
  height: 12px;
}

.theme-skel-tag {
  width: 44px;
  height: 18px;
}

@keyframes theme-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

.theme-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 4px;
}

.theme-dialog-actions {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}

.theme-save-hint {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

@media (max-width: 640px) {
  .theme-grid {
    grid-template-columns: 1fr;
  }
}
</style>
