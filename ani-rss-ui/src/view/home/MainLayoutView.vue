<template>
  <div class="app-shell">
    <aside class="app-nav">
      <div class="app-brand">
        <img class="app-logo" src="/icon.svg" alt="ANI-RSS">
        <span>ANI-RSS</span>
      </div>
      <el-menu
          :default-active="route.path"
          :ellipsis="false"
          class="app-menu"
          router>
        <el-menu-item index="/home">
          <el-icon>
            <House/>
          </el-icon>
          <span>首页</span>
        </el-menu-item>
        <el-menu-item index="/subscriptions">
          <el-icon>
            <Collection/>
          </el-icon>
          <span>订阅</span>
        </el-menu-item>
        <el-menu-item index="/downloads">
          <el-icon>
            <Download/>
          </el-icon>
          <span>下载</span>
        </el-menu-item>
        <el-menu-item index="/logs">
          <el-icon>
            <Tickets/>
          </el-icon>
          <span>日志</span>
        </el-menu-item>
        <el-menu-item index="/settings">
          <el-icon>
            <Setting/>
          </el-icon>
          <span>设置</span>
        </el-menu-item>
      </el-menu>
      <div class="app-nav-footer">
        <button
            class="theme-toggle-btn"
            type="button"
            :title="`当前：${currentThemeMode.tip}，点击切换`"
            @click="cycleThemeMode">
          <el-icon>
            <component :is="currentThemeMode.icon"/>
          </el-icon>
          <span>{{ currentThemeMode.label }}</span>
        </button>
      </div>
    </aside>
    <main class="app-main">
      <RouterView v-slot="{ Component }">
        <KeepAlive>
          <component :is="Component"/>
        </KeepAlive>
      </RouterView>
    </main>
    <!-- 登录后提示默认凭据，允许稍后处理，也可直接进入安全设置。 -->
    <el-dialog
        v-model="defaultLoginDialogVisible"
        append-to-body
        align-center
        center
        title="安全提醒"
        width="min(430px, calc(100vw - 32px))"
        :close-on-click-modal="false">
      <div class="default-login-body">
        <div class="default-login-hero">
          <span class="default-login-icon">
            <el-icon><Lock/></el-icon>
          </span>
          <div class="default-login-copy">
            <div class="default-login-title">请修改默认登录信息</div>
            <div class="default-login-desc">
              当前仍在使用默认用户名和密码，存在未授权访问风险。
            </div>
          </div>
        </div>

        <div class="default-login-tip">
          <span>请及时前往</span>
          <span class="default-login-path">设置 → 安全</span>
          <span>修改账号密码并保存设置</span>
        </div>
      </div>

      <template #footer>
        <div class="default-login-footer">
          <el-checkbox v-model="hideDefaultLoginReminder" class="default-login-preference">
            不再提醒
          </el-checkbox>
          <div class="default-login-actions">
            <el-button bg text @click="defaultLoginDialogVisible = false">稍后再说</el-button>
            <el-button type="primary" icon="Right" @click="openSecuritySettings">立即修改</el-button>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, markRaw, onMounted, ref} from "vue";
import {useLocalStorage} from "@vueuse/core";
import {RouterView, useRoute, useRouter} from "vue-router";
import {Collection, Download, House, Lock, Setting, Tickets} from "@element-plus/icons-vue";
import {Desktop, Moon, Sun} from "@vicons/fa";
import {initLayout, store} from "@/js/global.js";
import * as http from "@/js/http.js";

const route = useRoute()
const router = useRouter()
const themeModes = [
  {value: 'auto', label: '自动', tip: '跟随系统', icon: markRaw(Desktop)},
  {value: 'light', label: '浅色', tip: '浅色模式', icon: markRaw(Sun)},
  {value: 'dark', label: '深色', tip: '深色模式', icon: markRaw(Moon)}
]

const currentThemeMode = computed(() => {
  return themeModes.find(m => m.value === store.value) || themeModes[0]
})

const cycleThemeMode = () => {
  const idx = themeModes.findIndex(m => m.value === store.value)
  store.value = themeModes[(idx + 1) % themeModes.length].value
}
const defaultLoginDialogVisible = ref(false)
// 在当前浏览器持久化提醒偏好，刷新页面或重新登录后仍然生效。
const hideDefaultLoginReminder = useLocalStorage('hide-default-login-reminder', false)

/**
 * 未选择“不再提醒”时读取后端判断，页面内切换路由时不重复弹窗。
 */
const checkDefaultLogin = async () => {
  if (hideDefaultLoginReminder.value) {
    return
  }
  try {
    const res = await http.config()
    // 请求期间其他标签页也可能更新提醒偏好，展示前再次判断。
    defaultLoginDialogVisible.value = !hideDefaultLoginReminder.value && res.data?.login?.isDefault === true
  } catch {
    // 请求错误由接口层统一提示，避免影响主页面的正常展示。
  }
}

/**
 * 关闭提醒并定位到安全页签，复用现有账号密码修改及保存流程。
 */
const openSecuritySettings = () => {
  defaultLoginDialogVisible.value = false
  router.push({path: '/settings', query: {tab: 'security'}})
}

onMounted(() => {
  initLayout()
  checkDefaultLogin()
})
</script>

<style scoped>
.default-login-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 2px;
}

.default-login-hero {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.default-login-icon {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.14);
  border: 1px solid rgba(245, 158, 11, 0.28);
}

.default-login-copy {
  min-width: 0;
}

.default-login-title {
  font-size: 14.5px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.35;
}

.default-login-desc {
  margin-top: 4px;
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--el-text-color-secondary);
}

.default-login-tip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  font-size: 12px;
  color: var(--el-text-color-regular);
}

.default-login-path {
  display: inline-flex;
  align-items: center;
  height: 21px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.default-login-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.default-login-preference {
  margin: 0;
}

.default-login-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.default-login-actions .el-button {
  margin-left: 0;
}

.app-shell {
  width: 100%;
  height: 100%;
  display: flex;
}

.app-nav {
  width: 148px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  background: var(--app-nav-surface);
  border-right: 1px solid var(--app-border);
  backdrop-filter: blur(20px) saturate(150%);
  -webkit-backdrop-filter: blur(20px) saturate(150%);
}

.app-brand {
  height: 88px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--el-text-color-primary);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.app-logo {
  width: 36px;
  height: 36px;
  filter: drop-shadow(0 4px 12px rgba(232, 104, 67, 0.28));
  transition: transform 0.22s ease;
}

.app-brand:hover .app-logo {
  transform: scale(1.06);
}

.app-menu {
  flex: 1;
  border: 0;
  background: none;
  padding: 4px 0;
}

.app-menu :deep(.el-menu-item) {
  position: relative;
  height: 44px;
  margin: 6px 12px;
  padding: 0 12px !important;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border-radius: 11px;
  border: 1px solid transparent !important;
  color: var(--el-text-color-regular);
  font-weight: 500;
  transition: background-color 0.18s ease, color 0.18s ease, border-color 0.18s ease, transform 0.18s ease;
}

.app-menu :deep(.el-menu-item .el-icon) {
  margin-right: 0;
}

.app-menu :deep(.el-menu-item:hover) {
  background-color: var(--el-fill-color-light);
  color: var(--el-text-color-primary);
}

.app-menu :deep(.el-menu-item.is-active) {
  color: var(--el-color-primary);
  font-weight: 600;
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 24%, transparent) !important;
}

.app-menu :deep(.el-menu-item.is-active)::before {
  content: "";
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 18px;
  border-radius: 0 999px 999px 0;
  background: var(--el-color-primary);
}

.app-nav-footer {
  padding: 12px;
  border-top: 1px solid var(--app-border);
}

.theme-toggle-btn {
  width: 100%;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background-color 0.18s ease, border-color 0.18s ease, color 0.18s ease;
}

.theme-toggle-btn:hover {
  background: var(--el-fill-color-light);
  border-color: var(--app-border-hover);
  color: var(--el-text-color-primary);
}

.app-main {
  flex: 1;
  min-width: 0;
  height: 100%;
  overflow: hidden;
}

@media (max-width: 800px) {
  .app-shell {
    display: block;
    padding-bottom: calc(58px + env(safe-area-inset-bottom, 0px));
  }

  .app-nav {
    position: fixed;
    left: 0;
    bottom: 0;
    z-index: 10;
    width: 100%;
    padding-bottom: env(safe-area-inset-bottom, 0px);
    border-right: none;
    border-top: 1px solid var(--app-border);
  }

  .app-brand,
  .app-nav-footer {
    display: none;
  }

  .app-menu :deep(.el-menu-item.is-active)::before {
    display: none;
  }

  .app-menu {
    flex: none;
    height: 58px;
    display: flex;
    justify-content: space-around;
    gap: 4px;
    padding: 4px;
    box-sizing: border-box;
  }

  .app-menu :deep(.el-menu-item) {
    flex: 1;
    height: 50px;
    line-height: 1;
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: 4px;
    margin: 0;
    padding: 0 4px !important;
    transition: color var(--el-transition-duration), background-color var(--el-transition-duration);
  }

  .app-menu :deep(.el-menu-item .el-icon) {
    margin: 0;
  }

  .app-menu :deep(.el-menu-item span) {
    font-size: 12px;
  }

  .app-main {
    height: 100%;
  }
}
</style>
