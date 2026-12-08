<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      class="bgm-dialog"
      title="选择 Bangumi 条目"
      width="min(780px, calc(100vw - 24px))">
    <div class="bgm-dialog-content">
      <div class="bgm-search-container">
        <el-input
            v-model="name"
            class="bgm-search-input"
            placeholder="输入动画名称搜索 Bangumi 条目…"
            clearable
            @keyup.enter="search">
          <template #prefix>
            <el-icon><Search/></el-icon>
          </template>
        </el-input>
        <el-button type="primary" icon="Search" :loading="searchLoading" :disabled="!name.trim()" @click="search">
          搜索
        </el-button>
      </div>

      <div v-if="searchLoading" class="bgm-list bgm-skeleton-list" aria-busy="true" aria-label="正在搜索 Bangumi 条目">
        <div v-for="n in 5" :key="n" class="bgm-item-card is-skeleton">
          <div class="bgm-skel-cover"/>
          <div class="bgm-item-body">
            <div class="bgm-skel-line is-title"/>
            <div class="bgm-skel-line is-origin"/>
            <div class="bgm-skel-meta">
              <div class="bgm-skel-pill"/>
              <div class="bgm-skel-line is-url"/>
            </div>
          </div>
          <div class="bgm-skel-btn"/>
        </div>
      </div>

      <div v-else-if="!list.length" class="bgm-empty">
        <div class="bgm-empty-icon">
          <el-icon><Search/></el-icon>
        </div>
        <div class="bgm-empty-title">{{ name ? '没有找到匹配的条目' : '输入动画名称开始搜索' }}</div>
        <div class="bgm-empty-desc">支持中文名、日文原名或关键词检索</div>
      </div>

      <template v-else-if="list.length">
        <el-scrollbar max-height="58vh" class="bgm-scrollbar">
          <div class="bgm-list">
            <article
                v-for="item in list"
                :key="item.id"
                class="bgm-item-card"
                role="button"
                tabindex="0"
                @click="ok(item)"
                @keydown.enter="ok(item)">
              <img
                  class="bgm-cover"
                  :alt="item.name"
                  :src="proxyImage(item.images?.large)"
                  loading="lazy">
              <div class="bgm-item-body">
                <div class="bgm-item-title" :title="item.nameCn || item.name">
                  {{ item.nameCn || item.name }}
                </div>
                <div
                    v-if="item.nameCn && item.name !== item.nameCn"
                    class="bgm-item-origin"
                    :title="item.name">
                  {{ item.name }}
                </div>
                <div class="bgm-item-meta">
                  <span class="bgm-id-pill">#{{ item.id }}</span>
                  <a
                      v-if="item.url"
                      class="bgm-url-link"
                      :href="item.url"
                      target="_blank"
                      rel="noopener noreferrer"
                      @click.stop>
                    {{ item.url }}
                  </a>
                </div>
              </div>
              <el-button
                  class="bgm-select-btn"
                  type="primary"
                  plain
                  size="small"
                  icon="Check"
                  @click.stop="ok(item)">
                选择
              </el-button>
            </article>
          </div>
        </el-scrollbar>
        <div class="bgm-footer">
          <span class="bgm-count">共 <strong>{{ list.length }}</strong> 条结果</span>
          <el-button bg text size="small" icon="Close" @click="dialogVisible = false">关闭</el-button>
        </div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {Search} from "@element-plus/icons-vue";
import {proxyImage} from "@/js/global.js";
import * as http from "@/js/http.js";

const dialogVisible = ref(false)
const name = ref('')
const searchLoading = ref(false)
const list = ref([])

const search = () => {
  if (!name.value.trim()) {
    return
  }
  searchLoading.value = true
  http.searchBgm(name.value)
      .then(res => {
        list.value = res.data || []
      })
      .finally(() => {
        searchLoading.value = false
      })
}

const show = (s) => {
  name.value = ''
  list.value = []
  if (s) {
    name.value = s
    search()
  }
  dialogVisible.value = true
}

const ok = (it) => {
  emit('callback', it)
  dialogVisible.value = false
}

defineExpose({show})

const emit = defineEmits(['callback'])
</script>

<style scoped>
.bgm-dialog-content {
  display: flex;
  flex-direction: column;
  min-height: 320px;
}

.bgm-search-container {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  margin-bottom: 12px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: var(--el-fill-color-lighter);
}

.bgm-search-input {
  flex: 1;
}

.bgm-scrollbar {
  flex: 1;
}

.bgm-scrollbar :deep(.el-scrollbar__view) {
  padding: 2px 6px 6px 2px;
}

.bgm-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.bgm-item-card {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 14px 10px 10px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease, background-color 0.16s ease;
}

.bgm-item-card:hover {
  transform: translateY(-1px);
  border-color: color-mix(in srgb, var(--el-color-primary) 36%, transparent);
  background: var(--el-fill-color-light);
}

.bgm-cover {
  display: block;
  width: 48px;
  height: 68px;
  flex-shrink: 0;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-light);
}

.bgm-item-body {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.bgm-item-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  line-height: 1.35;
}

.bgm-item-origin {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.35;
}

.bgm-item-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 2px;
  min-width: 0;
}

.bgm-id-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.bgm-url-link {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  text-decoration: none;
  transition: color 0.14s ease;
}

.bgm-url-link:hover {
  color: var(--el-color-primary);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.bgm-select-btn {
  flex-shrink: 0;
}

.bgm-item-card.is-skeleton {
  cursor: default;
  pointer-events: none;
}

.bgm-skel-cover,
.bgm-skel-line,
.bgm-skel-pill,
.bgm-skel-btn {
  position: relative;
  overflow: hidden;
  background: var(--el-fill-color-light);
}

.bgm-skel-cover::after,
.bgm-skel-line::after,
.bgm-skel-pill::after,
.bgm-skel-btn::after {
  content: "";
  position: absolute;
  inset: 0;
  transform: translateX(-100%);
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.08), transparent);
  animation: bgm-shimmer 1.35s ease-in-out infinite;
}

.bgm-skel-cover {
  width: 48px;
  height: 68px;
  flex-shrink: 0;
  border-radius: 8px;
}

.bgm-skel-line {
  height: 12px;
  border-radius: 6px;
}

.bgm-skel-line.is-title {
  width: 56%;
  height: 15px;
}

.bgm-skel-line.is-origin {
  width: 38%;
  height: 11px;
}

.bgm-skel-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
}

.bgm-skel-pill {
  width: 58px;
  height: 18px;
  border-radius: 6px;
  flex-shrink: 0;
}

.bgm-skel-line.is-url {
  width: 160px;
  height: 11px;
}

.bgm-skel-btn {
  width: 64px;
  height: 26px;
  flex-shrink: 0;
  border-radius: 8px;
}

@keyframes bgm-shimmer {
  100% {
    transform: translateX(100%);
  }
}

.bgm-empty {
  flex: 1;
  display: flex;
  min-height: 240px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  text-align: center;
}

.bgm-empty-icon {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  margin-bottom: 4px;
}

.bgm-empty-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.bgm-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.bgm-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 12px;
  margin-top: 10px;
  border-top: 1px solid var(--app-border);
}

.bgm-count {
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.bgm-count strong {
  color: var(--el-text-color-primary);
}

@media (max-width: 600px) {
  .bgm-item-card {
    padding: 10px;
    gap: 10px;
  }

  .bgm-url-link {
    display: none;
  }
}
</style>
