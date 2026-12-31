<template>
  <div v-loading="loading" class="config-page app-page-layout">
    <PageHeaderView title="设置" :subtitle="activeDescription">
      <template #actions>
        <div v-if="!isReadOnlyTab" class="config-save-actions">
          <span v-if="hasUnsavedChanges" class="unsaved-pill" title="按 Ctrl+S / Cmd+S 快速保存">
            <span class="unsaved-dot"/>
            未保存
          </span>
          <el-button
              class="auto-button"
              icon="Check"
              :disabled="loading"
              :loading="configButtonLoading"
              type="primary"
              @click="saveConfig">
            保存
          </el-button>
        </div>
      </template>
    </PageHeaderView>
    <div class="config-content app-page-content">
      <el-tabs v-model="activeName" class="segmented-tabs config-tabs">
        <el-tab-pane
            v-for="tab in tabs"
            :key="tab.name"
            :name="tab.name"
            :lazy="true">
          <template #label>
            <span class="config-tab-label">
              <el-icon class="config-tab-icon">
                <component :is="tab.icon"/>
              </el-icon>
              <span>{{ tab.label }}</span>
            </span>
          </template>
          <el-scrollbar class="config-scrollbar">
            <div class="tab-scroll-content app-page-padding">
              <DownloadView v-if="tab.name === 'download'" v-model:config="config"/>
              <div v-else class="settings-glass-card">
                <BasicView v-if="tab.name === 'basic'" v-model:config="config"/>
                <ExcludeView
                    v-else-if="tab.name === 'exclude'"
                    v-model:exclude="config.exclude"
                    :show-text="true"/>
                <ProxyView v-else-if="tab.name === 'proxy'" v-model:config="config"/>
                <Security v-else-if="tab.name === 'security'" :config="config"/>
                <NotificationView v-else-if="tab.name === 'notification'" v-model:config="config"/>
                <PluginView v-else-if="tab.name === 'plugin'"/>
                <AfdianView v-else-if="tab.name === 'afdian'" :config="config"/>
                <AboutView v-else-if="tab.name === 'about'" :config="config" :active="activeName === 'about'"/>
              </div>
            </div>
          </el-scrollbar>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import {computed, onMounted, provide, ref, watch} from "vue";
import {useRoute} from "vue-router";
import {useEventListener} from "@vueuse/core";
import {ElMessage} from "element-plus";
import {Bell, CircleClose, CoffeeCup, Connection, Download, Grid, InfoFilled, Lock, Operation} from "@element-plus/icons-vue";
import {md5} from "js-md5";
import ExcludeView from "@/view/config/ExcludeView.vue";
import NotificationView from "@/view/config/NotificationView.vue";
import PluginView from "@/view/config/PluginView.vue";
import ProxyView from "@/view/config/ProxyView.vue";
import DownloadView from "@/view/config/DownloadView.vue";
import BasicView from "@/view/config/BasicView.vue";
import AboutView from "@/view/config/AboutView.vue";
import Security from "@/view/config/SecurityView.vue";
import AfdianView from "@/view/config/AfdianView.vue";
import PageHeaderView from "@/view/custom/PageHeaderView.vue";
import {configData} from "@/js/config.js";
import {applyThemeUrl} from "@/js/global.js";
import * as http from "@/js/http.js";

const configButtonLoading = ref(false)
const loading = ref(true)

const config = ref(configData)
const savedSnapshot = ref('')
const route = useRoute()

const activeName = ref('download')
const tabs = [
  {name: 'download', label: '下载设置', description: '下载器、目录与任务行为', icon: Download},
  {name: 'basic', label: '基本设置', description: '订阅、命名、刮削与备份', icon: Operation},
  {name: 'exclude', label: '全局排除', description: '统一排除不需要的资源', icon: CircleClose},
  {name: 'proxy', label: '代理', description: '网络代理与连接配置', icon: Connection},
  {name: 'security', label: '安全', description: '账号与访问安全', icon: Lock},
  {name: 'notification', label: '通知', description: '消息渠道与事件通知', icon: Bell},
  {name: 'plugin', label: '插件', description: '浏览、安装与更新扩展插件', icon: Grid, readOnly: true},
  {name: 'afdian', label: '捐赠', description: '支持项目持续维护', icon: CoffeeCup, readOnly: true},
  {name: 'about', label: '关于', description: '版本信息与项目链接', icon: InfoFilled, readOnly: true}
]
const activeTab = computed(() => tabs.find(tab => tab.name === activeName.value))
const activeDescription = computed(() => activeTab.value?.description || '')
const isReadOnlyTab = computed(() => Boolean(activeTab.value?.readOnly))
const hasUnsavedChanges = computed(() => {
  if (loading.value || !savedSnapshot.value) {
    return false
  }
  try {
    return JSON.stringify(config.value) !== savedSnapshot.value
  } catch {
    return false
  }
})

// 支持从登录提醒定位页签，设置页被 KeepAlive 缓存后也能响应跳转。
watch(() => route.query.tab, tab => {
  if (route.path === '/settings' && tabs.some(item => item.name === tab)) {
    activeName.value = tab
  }
}, {immediate: true})

const loadConfig = () => {
  loading.value = true
  http.config()
      .then(res => {
        config.value = res.data
        savedSnapshot.value = JSON.stringify(res.data)
      })
      .finally(() => {
        loading.value = false
      })
}

/**
 * 保存设置并返回保存结果，Bangumi 授权也使用相同的表单处理和保存状态。
 */
const saveConfig = () => {
  if (loading.value || configButtonLoading.value) {
    return false
  }
  const prevTheme = (() => {
    try {
      return JSON.parse(savedSnapshot.value || '{}')?.theme || {}
    } catch {
      return {}
    }
  })()

  configButtonLoading.value = true
  // 只把本次提交的内容标记为已保存，保留请求期间的新修改。
  const snapshot = JSON.stringify(config.value)
  const my_config = JSON.parse(snapshot)

  let username = my_config.login.username.trim()
  let password = my_config.login.password.trim()

  my_config.login.username = username
  if (password) {
    my_config.login.password = md5(password);
  }

  // OAuth 令牌由服务端管理，不回传页面打开时的旧值。
  delete my_config.bgmRefreshToken
  if (my_config.bgmTokenType === 'AUTO') {
    delete my_config.bgmToken
  }

  return http.setConfig(my_config)
      .then(res => {
        savedSnapshot.value = snapshot
        if ((my_config.theme?.url || '') !== (prevTheme.url || '') || my_config.theme?.t !== prevTheme.t) {
          applyThemeUrl(my_config.theme?.url || '', my_config.theme?.t)
        }
        ElMessage.success(res.message)
        window.$reLoadList?.()
        return true
      })
      .finally(() => {
        configButtonLoading.value = false
      })
}

// 让嵌套在基本设置内的 Bangumi 面板复用保存流程，无需刷新设置页。
provide('saveConfig', saveConfig)

useEventListener(window, 'keydown', event => {
  if (route.path !== '/settings' || isReadOnlyTab.value) {
    return
  }
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
    event.preventDefault()
    saveConfig()
  }
})

onMounted(() => {
  loadConfig()
})
</script>
<style scoped>
.config-page {
  padding-bottom: 4px;
}

.config-save-actions {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.unsaved-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.13);
  border: 1px solid rgba(251, 191, 36, 0.26);
  white-space: nowrap;
}

.unsaved-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #fbbf24;
  box-shadow: 0 0 8px rgba(251, 191, 36, 0.85);
}

.config-tabs {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.config-tabs :deep(.el-tabs__header) {
  flex-shrink: 0;
  padding-left: 24px;
  padding-right: 24px;
}

.config-tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.config-tab-icon {
  font-size: 14px;
}

.config-tabs :deep(.el-tabs__content) {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  background: transparent;
}

.config-tabs :deep(.el-tab-pane) {
  height: 100%;
}

.config-scrollbar {
  height: 100%;
}

.tab-scroll-content {
  width: 100%;
  min-width: 0;
  padding-top: 4px;
  padding-bottom: 36px;
}

.settings-glass-card {
  width: 100%;
  padding: 22px 26px;
  border-radius: var(--app-card-radius, 14px);
  border: 1px solid var(--app-border);
  background: var(--app-surface-strong);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
}

.config-tabs :deep(.el-alert) {
  border-radius: 10px;
}

@media (max-width: 800px) {
  .config-tabs :deep(.el-tabs__header) {
    padding-left: 12px;
    padding-right: 12px;
  }
}

@media (max-width: 700px) {
  .tab-scroll-content {
    padding-top: 4px;
    padding-bottom: 28px;
  }

  .settings-glass-card {
    padding: 16px 14px;
  }

  .unsaved-pill {
    display: none;
  }
}
</style>
