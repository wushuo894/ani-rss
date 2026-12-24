<template>
  <div class="plugin-page full-width">
    <div v-if="needRestart" class="restart-banner">
      <div class="restart-banner-main">
        <el-icon class="restart-banner-icon"><WarningFilled/></el-icon>
        <div>
          <div class="restart-banner-title">插件已变更，需要重启 ANI-RSS 后生效</div>
          <div class="restart-banner-desc">新安装、更新或卸载的插件将在服务重启后自动加载或移除。</div>
        </div>
      </div>
      <el-button
          type="warning"
          size="small"
          :loading="restarting"
          icon="RefreshRight"
          @click="confirmRestart">
        立即重启
      </el-button>
    </div>

    <div class="plugin-header">
      <div>
        <div class="plugin-title-row">
          <h3>插件市场</h3>
          <span v-if="currentAniVersion" class="ani-version-pill">ANI-RSS v{{ currentAniVersion }}</span>
          <span v-if="updateCount > 0" class="update-count-pill">{{ updateCount }} 个可更新</span>
        </div>
        <p class="plugin-subtitle">浏览官方与社区插件源，支持一键安装、版本检测与在线更新</p>
      </div>
      <div class="plugin-header-actions">
        <el-button
            v-if="updatableCount > 0"
            type="warning"
            :loading="updatingAll"
            :disabled="Boolean(operatingKey) || loading"
            icon="Download"
            @click="handleUpdateAll">
          一键更新全部 ({{ updatableCount }})
        </el-button>
        <UploadView
            url="api/plugins/upload"
            :callback="handleUploadCallback"
            :extensions="['jar']">
          <el-button icon="Upload" :disabled="updatingAll">
            上传插件
          </el-button>
        </UploadView>
        <el-button
            :disabled="updatingAll"
            icon="Setting"
            @click="pluginSourceDialogRef?.show()">
          插件源
        </el-button>
        <el-button
            :loading="loading"
            :disabled="updatingAll"
            icon="Refresh"
            @click="loadPlugins(true)">
          刷新插件源
        </el-button>
      </div>
    </div>

    <div class="plugin-toolbar">
      <div class="plugin-search-group">
        <el-input
            v-model.trim="keyword"
            clearable
            class="plugin-search-input"
            placeholder="搜索插件名称、简介或作者...">
          <template #prefix>
            <el-icon><Search/></el-icon>
          </template>
        </el-input>
        <el-select
            v-model="sortMode"
            class="plugin-sort-select"
            aria-label="插件排序方式">
          <template #prefix>
            <el-icon><Sort/></el-icon>
          </template>
          <el-option label="默认" value="default"/>
          <el-option label="名称" value="name"/>
        </el-select>
      </div>

      <div class="plugin-filter-chips">
        <button
            v-for="chip in filterChips"
            :key="chip.value"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': activeFilter === chip.value }"
            @click="activeFilter = chip.value">
          <span>{{ chip.label }}</span>
          <span v-if="chip.count > 0" class="filter-chip-count">{{ chip.count }}</span>
        </button>
      </div>
    </div>

    <div v-if="loading" class="plugin-grid">
      <div v-for="i in 3" :key="i" class="plugin-card plugin-card-skeleton">
        <el-skeleton animated>
          <template #template>
            <div class="skeleton-top">
              <el-skeleton-item variant="text" style="width: 42%; height: 18px;"/>
              <el-skeleton-item variant="text" style="width: 20%; height: 18px;"/>
            </div>
            <el-skeleton-item variant="text" style="width: 92%; margin-top: 12px;"/>
            <el-skeleton-item variant="text" style="width: 68%; margin-top: 8px;"/>
            <div class="skeleton-bottom">
              <el-skeleton-item variant="text" style="width: 30%; height: 22px;"/>
              <el-skeleton-item variant="button" style="width: 72px; height: 28px;"/>
            </div>
          </template>
        </el-skeleton>
      </div>
    </div>

    <el-empty
        v-else-if="filteredPlugins.length === 0"
        class="plugin-empty"
        description="没有匹配的插件"/>

    <div v-else class="plugin-grid">
      <article
          v-for="item in filteredPlugins"
          :key="item.filename || item.id || item.name"
          class="plugin-card"
          :class="[
            `is-type-${String(item.type || 'other').toLowerCase()}`,
            { 'is-installed': item.installed, 'has-update': item.hasUpdate }
          ]">
        <div class="plugin-card-head">
          <div class="plugin-card-identity">
            <span class="plugin-icon-box" :class="`is-${String(item.type || 'other').toLowerCase()}`">
              <el-icon><component :is="typeIcon(item.type)"/></el-icon>
            </span>
            <div class="plugin-title-stack">
              <div class="plugin-card-title-wrap">
                <span class="plugin-card-name" :title="item.name">{{ item.name }}</span>
                <span v-if="item.hasUpdate" class="status-badge is-update">有更新</span>
                <span v-else-if="item.installed" class="status-badge is-installed">已安装</span>
                <span v-if="item.compatible === false" class="status-badge is-incompatible">不兼容</span>
              </div>
              <div v-if="item.author" class="plugin-author-row">
                <span class="plugin-author" :title="`@${item.author}`">@{{ item.author }}</span>
              </div>
              <div v-if="item.version || item.installedVersion || item.minVersion" class="plugin-sub-meta">
                <span v-if="item.hasUpdate" class="plugin-version is-update">
                  v{{ item.installedVersion || '?' }} → v{{ item.version }}
                </span>
                <span v-else-if="item.installed && item.installedVersion" class="plugin-version">
                  v{{ item.installedVersion }}
                </span>
                <span v-else-if="item.version" class="plugin-version">
                  v{{ item.version }}
                </span>
                <template v-if="item.minVersion">
                  <span v-if="item.version || item.installedVersion" class="meta-dot">·</span>
                  <span class="plugin-min-ver" :class="{ 'is-danger': item.compatible === false }">
                    ≥ {{ item.minVersion }}
                  </span>
                </template>
              </div>
            </div>
          </div>
          <a
              v-if="resolveHomepage(item)"
              class="plugin-home-link"
              :href="resolveHomepage(item)"
              target="_blank"
              rel="noopener noreferrer"
              title="查看 GitHub 仓库">
            <el-icon><Link/></el-icon>
          </a>
        </div>

        <p class="plugin-card-desc" :title="item.description || '暂无简介'">
          {{ item.description || '暂无简介' }}
        </p>

        <div class="plugin-card-footer">
          <div class="plugin-tags">
            <span v-if="typeLabel(item.type)" class="type-badge" :class="`is-${String(item.type).toLowerCase()}`">
              {{ typeLabel(item.type) }}
            </span>
            <span v-if="item.thirdParty && item.sourceName" class="source-badge" :title="`来自第三方源: ${item.sourceName}`">
              {{ item.sourceName }}
            </span>
            <span v-for="tag in displayTags(item)" :key="tag" class="plugin-tag">{{ tag }}</span>
          </div>
          <div class="plugin-actions">
            <el-button
                v-if="item.installed"
                size="small"
                text
                type="danger"
                :loading="operatingKey === `del:${item.filename}`"
                :disabled="Boolean(operatingKey)"
                @click="handleDelete(item)">
              卸载
            </el-button>
            <el-button
                v-if="canDownload(item)"
                size="small"
                round
                :type="item.hasUpdate ? 'warning' : (item.installed ? '' : 'primary')"
                :loading="operatingKey === `install:${item.filename}`"
                :disabled="Boolean(operatingKey) || item.compatible === false"
                @click="handleInstall(item)">
              {{ item.hasUpdate ? '更新' : (item.installed ? '重装' : '安装') }}
            </el-button>
          </div>
        </div>
      </article>
    </div>

    <PluginSourceDialogView
        ref="pluginSourceDialogRef"
        @saved="loadPlugins(true)"/>
  </div>
</template>

<script setup>
import {computed, onMounted, ref, watch} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {Bell, Box, Download, Link, Monitor, Search, Sort, VideoPlay, WarningFilled} from "@element-plus/icons-vue";
import UploadView from "@/view/custom/UploadView.vue";
import PluginSourceDialogView from "@/view/config/PluginSourceDialogView.vue";
import * as http from "@/js/http.js";
import {restartService} from "@/js/restart.js";

const loading = ref(true)
const updatingAll = ref(false)
const restarting = ref(false)
const needRestart = ref(false)
const operatingKey = ref('')
const PLUGIN_SORT_KEY = 'ani-rss-plugin-sort'
const keyword = ref('')
const activeFilter = ref('all')
const sortMode = ref(localStorage.getItem(PLUGIN_SORT_KEY) === 'name' ? 'name' : 'default')

watch(sortMode, val => {
  try {
    localStorage.setItem(PLUGIN_SORT_KEY, val)
  } catch (_) {
  }
})

const pluginSourceDialogRef = ref(null)
const currentAniVersion = ref('')
const sourceTags = ref([])
const pluginList = ref([])

const installedCount = computed(() => pluginList.value.filter(p => p.installed).length)
const updateCount = computed(() => pluginList.value.filter(p => p.hasUpdate).length)
const updatableCount = computed(() => pluginList.value.filter(p => p.installed && p.hasUpdate && p.compatible !== false).length)

const filterChips = computed(() => {
  const chips = [
    {label: '全部', value: 'all', count: pluginList.value.length},
    {label: '已安装', value: '__installed__', count: installedCount.value},
    {label: '可更新', value: '__update__', count: updateCount.value}
  ]
  for (const tag of sourceTags.value) {
    chips.push({
      label: tag,
      value: `tag:${tag}`,
      count: pluginList.value.filter(p => (p.tags || []).includes(tag)).length
    })
  }
  return chips
})

const filteredPlugins = computed(() => {
  const q = keyword.value.toLowerCase()
  const result = pluginList.value.filter(item => {
    if (activeFilter.value === '__installed__' && !item.installed) {
      return false
    }
    if (activeFilter.value === '__update__' && !item.hasUpdate) {
      return false
    }
    if (activeFilter.value.startsWith('tag:')) {
      const tag = activeFilter.value.slice(4)
      if (!(item.tags || []).includes(tag)) {
        return false
      }
    }
    if (!q) {
      return true
    }
    return [item.name, item.description, item.author, item.id, item.filename, item.sourceName]
        .filter(Boolean)
        .some(text => String(text).toLowerCase().includes(q))
  })

  // 已安装的插件始终优先显示在前面；组内按当前排序方式（默认源顺序或名称自然顺序）排列
  return result.sort((a, b) => {
    const aInstalled = Boolean(a.installed)
    const bInstalled = Boolean(b.installed)
    if (aInstalled !== bInstalled) {
      return aInstalled ? -1 : 1
    }
    if (sortMode.value !== 'name') {
      return 0
    }
    return String(a.name || a.id || '').localeCompare(String(b.name || b.id || ''), 'zh-CN', {
      numeric: true,
      sensitivity: 'base'
    })
  })
})

const canDownload = item => Boolean(item.owner && item.repo && item.filename)

const resolveHomepage = item => {
  if (item.homepage) {
    return item.homepage
  }
  if (item.owner && item.repo) {
    return `https://github.com/${item.owner}/${item.repo}`
  }
  return ''
}

const loadPlugins = (refresh = false) => {
  loading.value = true
  http.plugins(refresh)
      .then(res => {
        const data = res.data || {}
        sourceTags.value = Array.isArray(data.tags) ? data.tags : []
        pluginList.value = Array.isArray(data.plugins) ? data.plugins : []
        currentAniVersion.value = data.currentAniVersion || ''
      })
      .finally(() => {
        loading.value = false
      })
}

const handleUploadCallback = res => {
  const {code, message} = res || {}
  if (code === 200) {
    needRestart.value = true
    ElMessage.success(message || '插件上传成功，请重启 ANI-RSS 后生效')
    loadPlugins(false)
    return
  }
  ElMessage.error(message || '插件上传失败')
}

const handleUpdateAll = () => {
  updatingAll.value = true
  http.updateAllPlugins()
      .then(res => {
        const updated = Array.isArray(res.data) ? res.data : []
        if (updated.length > 0) {
          needRestart.value = true
        }
        ElMessage.success(res.message || '插件更新完成，请重启 ANI-RSS 后生效')
        loadPlugins(false)
      })
      .finally(() => {
        updatingAll.value = false
      })
}

const typeLabelMap = {
  download: '下载器',
  webui: 'WebUI',
  notification: '通知',
  player: '播放器'
}

const typeLabel = type => {
  if (!type) {
    return ''
  }
  return typeLabelMap[String(type).toLowerCase()] || type
}

const typeIconMap = {
  download: Download,
  webui: Monitor,
  notification: Bell,
  player: VideoPlay
}

const typeIcon = type => typeIconMap[String(type || '').toLowerCase()] || Box

// 过滤掉与类型徽章同名的重复标签，避免底部标签栏冗余
const displayTags = item => {
  const label = typeLabel(item?.type)
  return (item?.tags || []).filter(tag => tag !== label)
}

const doInstall = item => {
  operatingKey.value = `install:${item.filename}`
  http.installPlugin(item)
      .then(res => {
        needRestart.value = true
        ElMessage.success(res.message || '插件安装/更新成功，请重启 ANI-RSS 后生效')
        loadPlugins(false)
      })
      .finally(() => {
        operatingKey.value = ''
      })
}

const handleInstall = item => {
  const proceed = () => {
    // WebUI 插件互斥提醒：若本地已装其他 WebUI 插件，安装前提示将自动替换旧 WebUI
    if (String(item.type || '').toLowerCase() === 'webui') {
      const otherWebUI = pluginList.value.find(
          p => p.installed && String(p.type || '').toLowerCase() === 'webui' && p.filename !== item.filename
      )
      if (otherWebUI) {
        ElMessageBox.confirm(
            `当前已安装其他 WebUI 插件「${otherWebUI.name}」，安装「${item.name}」将自动替换旧的 WebUI 插件，重启后生效。是否继续？`,
            '替换 WebUI 插件',
            {
              confirmButtonText: '继续替换',
              cancelButtonText: '取消',
              type: 'warning'
            }
        ).then(() => doInstall(item)).catch(() => {})
        return
      }
    }
    doInstall(item)
  }

  // 第三方插件首次安装时弹出安全确认
  if (item.thirdParty && !item.installed) {
    ElMessageBox.confirm(
        `「${item.name}」来自第三方插件源「${item.sourceName || '第三方源'}」。插件具有与 ANI-RSS 相同的系统权限，请确认信任该来源后再继续安装。`,
        '安装第三方插件',
        {
          confirmButtonText: '确认安装',
          cancelButtonText: '取消',
          type: 'warning'
        }
    ).then(proceed).catch(() => {})
    return
  }

  proceed()
}

const handleDelete = item => {
  const isWebUI = String(item.type || '').toLowerCase() === 'webui'
  const confirmText = isWebUI
      ? `确定卸载 WebUI 插件「${item.name}」（${item.filename}）吗？卸载并重启 ANI-RSS 后将恢复默认内置界面。`
      : `确定卸载插件「${item.name}」（${item.filename}）吗？卸载后需重启 ANI-RSS 生效。`
  ElMessageBox.confirm(
      confirmText,
      '卸载插件',
      {
        confirmButtonText: '确认卸载',
        cancelButtonText: '取消',
        type: 'warning'
      }
  ).then(() => {
    operatingKey.value = `del:${item.filename}`
    return http.deletePlugin(item.filename)
        .then(res => {
          needRestart.value = true
          ElMessage.success(res.message || '插件已卸载，请重启 ANI-RSS 后生效')
          loadPlugins(false)
        })
        .finally(() => {
          operatingKey.value = ''
        })
  }).catch(() => {})
}

const confirmRestart = () => {
  ElMessageBox.confirm(
      '立即重启 ANI-RSS 以加载最新插件变更？重启期间页面将短暂断开。',
      '重启服务',
      {
        confirmButtonText: '立即重启',
        cancelButtonText: '稍后手动重启',
        type: 'warning'
      }
  ).then(async () => {
    restarting.value = true
    try {
      await restartService({
        text: '正在重启 ANI-RSS 以加载插件变更…'
      })
    } finally {
      restarting.value = false
    }
  }).catch(() => {})
}

onMounted(() => {
  loadPlugins(false)
})
</script>

<style scoped>
.plugin-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.restart-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid rgba(245, 158, 11, 0.35);
  background: rgba(245, 158, 11, 0.1);
}

.restart-banner-main {
  display: flex;
  align-items: center;
  gap: 10px;
}

.restart-banner-icon {
  font-size: 20px;
  color: #f59e0b;
  flex-shrink: 0;
}

.restart-banner-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.restart-banner-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.plugin-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.plugin-header-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.plugin-header-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.plugin-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.plugin-title-row h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.ani-version-pill,
.update-count-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.ani-version-pill {
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.update-count-pill {
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.14);
  border: 1px solid rgba(245, 158, 11, 0.3);
}

.plugin-subtitle {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.plugin-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.plugin-search-group {
  display: flex;
  align-items: center;
  gap: 8px;
  max-width: 100%;
}

.plugin-search-input {
  width: 240px;
  max-width: 100%;
}

.plugin-sort-select {
  width: 108px;
  flex-shrink: 0;
}

.plugin-filter-chips {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 11px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.filter-chip:hover {
  border-color: var(--app-border-hover);
  color: var(--el-text-color-primary);
}

.filter-chip.is-active {
  color: var(--el-color-primary);
  border-color: color-mix(in srgb, var(--el-color-primary) 40%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  font-weight: 600;
}

.filter-chip-count {
  font-size: 11px;
  opacity: 0.78;
}

.plugin-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 14px;
}

.plugin-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  border-radius: 14px;
  border: 1px solid var(--app-border);
  background: var(--app-surface, var(--el-fill-color-lighter));
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
  transition: border-color 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
}

.plugin-card:hover {
  transform: translateY(-2px);
  border-color: var(--app-border-hover);
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.09);
}

.plugin-card.is-installed {
  border-color: rgba(52, 211, 153, 0.28);
}

.plugin-card.has-update {
  border-color: rgba(245, 158, 11, 0.42);
  box-shadow: 0 4px 16px rgba(245, 158, 11, 0.08);
}

.plugin-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.plugin-card-identity {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
  flex: 1;
}

.plugin-icon-box {
  width: 42px;
  height: 42px;
  border-radius: 11px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: var(--el-color-primary);
  background: linear-gradient(
      135deg,
      color-mix(in srgb, var(--el-color-primary) 18%, transparent),
      color-mix(in srgb, var(--el-color-primary) 8%, transparent)
  );
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 24%, transparent);
}

.plugin-icon-box.is-webui {
  color: #a78bfa;
  background: linear-gradient(135deg, rgba(167, 139, 250, 0.22), rgba(167, 139, 250, 0.08));
  border-color: rgba(167, 139, 250, 0.3);
}

.plugin-icon-box.is-notification {
  color: #10b981;
  background: linear-gradient(135deg, rgba(16, 185, 129, 0.22), rgba(16, 185, 129, 0.08));
  border-color: rgba(16, 185, 129, 0.3);
}

.plugin-icon-box.is-player {
  color: #f59e0b;
  background: linear-gradient(135deg, rgba(245, 158, 11, 0.22), rgba(245, 158, 11, 0.08));
  border-color: rgba(245, 158, 11, 0.3);
}

.plugin-title-stack {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
  flex: 1;
}

.plugin-card-title-wrap {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.plugin-card-name {
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.plugin-author-row {
  display: flex;
  align-items: center;
  min-width: 0;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  line-height: 1.3;
}

.plugin-author {
  font-weight: 500;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.plugin-sub-meta {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: nowrap;
  min-width: 0;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.3;
}

.meta-dot {
  flex-shrink: 0;
  opacity: 0.45;
}

.plugin-version,
.plugin-min-ver {
  flex-shrink: 0;
  white-space: nowrap;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-variant-numeric: tabular-nums;
}

.plugin-version.is-update {
  color: #f59e0b;
  font-weight: 600;
}

.plugin-min-ver {
  opacity: 0.8;
}

.plugin-min-ver.is-danger {
  color: #f87171;
  opacity: 1;
  font-weight: 600;
}

.type-badge,
.status-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 600;
  flex-shrink: 0;
  white-space: nowrap;
}

.status-badge {
  height: 18px;
  border-radius: 999px;
  font-size: 10px;
}

.type-badge {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 24%, transparent);
}

.type-badge.is-webui {
  color: #a78bfa;
  background: rgba(167, 139, 250, 0.14);
  border-color: rgba(167, 139, 250, 0.28);
}

.type-badge.is-notification {
  color: #10b981;
  background: rgba(16, 185, 129, 0.14);
  border-color: rgba(16, 185, 129, 0.28);
}

.type-badge.is-player {
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.14);
  border-color: rgba(245, 158, 11, 0.28);
}

.status-badge.is-installed {
  color: #10b981;
  background: rgba(16, 185, 129, 0.14);
  border: 1px solid rgba(16, 185, 129, 0.28);
}

.status-badge.is-update {
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.15);
  border: 1px solid rgba(245, 158, 11, 0.34);
}

.status-badge.is-incompatible {
  color: #f87171;
  background: rgba(248, 113, 113, 0.14);
  border: 1px solid rgba(248, 113, 113, 0.28);
}

.plugin-home-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  border: 1px solid transparent;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
  transition: color 0.16s ease, background-color 0.16s ease, border-color 0.16s ease;
}

.plugin-home-link:hover {
  color: var(--el-color-primary);
  background: var(--el-fill-color-light);
  border-color: var(--app-border);
}

.plugin-card-desc {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
  opacity: 0.86;
  flex: 1;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  overflow: hidden;
  min-height: 3.2em;
}

.plugin-card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid color-mix(in srgb, var(--app-border) 75%, transparent);
}

.plugin-tags {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: wrap;
  min-width: 0;
}

.plugin-tag {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 500;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid color-mix(in srgb, var(--app-border) 70%, transparent);
}

.plugin-actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.skeleton-top,
.skeleton-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.skeleton-bottom {
  margin-top: 18px;
}

.plugin-empty {
  padding: 24px 0;
}

.source-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 600;
  color: var(--el-color-warning);
  background: color-mix(in srgb, var(--el-color-warning) 12%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-warning) 30%, transparent);
}
</style>
