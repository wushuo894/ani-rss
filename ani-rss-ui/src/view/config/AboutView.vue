<template>
  <div class="about-page">
    <section class="about-hero">
      <div class="about-brand">
        <div class="about-logo-wrap">
          <img alt="icon.svg" class="about-logo" src="/public/icon.svg"/>
        </div>
        <div class="about-brand-info">
          <div class="about-title-row">
            <h1>ANI-RSS</h1>
            <el-tooltip
                :content="buildIdentity"
                :disabled="!buildIdentity"
                placement="top">
              <span class="about-version-pill">v{{ currentVersion }}</span>
            </el-tooltip>
          </div>
          <p class="about-tagline">基于 RSS 自动追番、订阅、下载、刮削与洗版</p>
        </div>
      </div>

      <div class="about-links">
        <button type="button" class="about-link-card" @click="openUrl('https://github.com/wushuo894/ani-rss')">
          <el-icon class="about-link-icon"><Github/></el-icon>
          <span>GitHub</span>
        </button>
        <button type="button" class="about-link-card" @click="openUrl('https://docs.wushuo.top')">
          <el-icon class="about-link-icon"><Book/></el-icon>
          <span>使用文档</span>
        </button>
        <button type="button" class="about-link-card" @click="openUrl('https://t.me/ani_rss')">
          <el-icon class="about-link-icon"><Telegram/></el-icon>
          <span>TG 交流群</span>
        </button>
      </div>
    </section>

    <section class="about-controls" v-loading.fullscreen.lock="actionLoading">
      <div class="about-controls-heading">
        <h4>服务控制与更新</h4>
        <span>管理当前实例的运行状态与版本升级</span>
      </div>
      <div class="about-action-grid">
        <el-badge :hidden="!updateInfo?.update" class="about-action-badge" value="new">
          <el-button
              :loading="updateChecking"
              class="about-action-btn"
              icon="Top"
              type="success"
              plain
              @click="dialogVisible = true">
            {{ updateInfo?.update ? '发现新版本' : '版本更新' }}
          </el-button>
        </el-badge>
        <el-button class="about-action-btn" icon="RefreshRight" type="warning" plain @click="confirmStop(0)">
          重启服务
        </el-button>
        <el-button class="about-action-btn" icon="SwitchButton" type="danger" plain @click="confirmStop(1)">
          关闭服务
        </el-button>
        <el-button class="about-action-btn" icon="Back" plain @click="confirmLogout">
          退出登录
        </el-button>
      </div>
    </section>

    <section class="about-controls about-jvm">
      <div class="about-controls-heading about-jvm-heading">
        <div>
          <h4>运行环境与 JVM</h4>
          <span>实时查看 JDK、内存占用、线程与 GC 状态</span>
        </div>
        <div class="jvm-header-actions">
          <el-button
              size="small"
              bg
              text
              icon="DocumentCopy"
              :disabled="!jvmInfo"
              @click="copyDiagnosticInfo">
            复制诊断信息
          </el-button>
          <el-button
              size="small"
              bg
              text
              icon="Refresh"
              :loading="jvmLoading"
              @click="loadJvmInfo">
            刷新
          </el-button>
        </div>
      </div>

      <div v-if="jvmLoading && !jvmInfo" class="jvm-skeleton">
        <div class="jvm-kpi-grid">
          <div v-for="idx in 4" :key="idx" class="jvm-kpi-card is-skeleton">
            <span class="sk sk-label"/>
            <span class="sk sk-val"/>
            <span class="sk sk-sub"/>
          </div>
        </div>
      </div>

      <div v-else-if="jvmInfo" class="jvm-body">
        <div class="jvm-kpi-grid">
          <div class="jvm-kpi-card">
            <div class="jvm-kpi-top">
              <span class="jvm-kpi-label">堆内存</span>
              <span class="jvm-pct-pill" :class="heapToneClass">{{ heapPercent }}%</span>
            </div>
            <div class="jvm-kpi-value">
              {{ formatBytes(jvmInfo.heapUsed) }}
              <span class="jvm-kpi-total">/ {{ formatBytes(jvmInfo.heapMax) }}</span>
            </div>
            <div class="jvm-progress-track">
              <div class="jvm-progress-fill" :class="heapToneClass" :style="{ width: `${Math.min(heapPercent, 100)}%` }"/>
            </div>
            <div class="jvm-kpi-sub">已提交 {{ formatBytes(jvmInfo.heapCommitted) }}</div>
          </div>

          <div class="jvm-kpi-card">
            <div class="jvm-kpi-top">
              <span class="jvm-kpi-label">非堆内存</span>
            </div>
            <div class="jvm-kpi-value">{{ formatBytes(jvmInfo.nonHeapUsed) }}</div>
            <div class="jvm-kpi-sub">
              已提交 {{ formatBytes(jvmInfo.nonHeapCommitted) }}
              <template v-if="jvmInfo.nonHeapMax > 0"> · 上限 {{ formatBytes(jvmInfo.nonHeapMax) }}</template>
            </div>
          </div>

          <div class="jvm-kpi-card">
            <div class="jvm-kpi-top">
              <span class="jvm-kpi-label">活动线程</span>
            </div>
            <div class="jvm-kpi-value">{{ jvmInfo.threadCount }}</div>
            <div class="jvm-kpi-sub">峰值 {{ jvmInfo.peakThreadCount }} · 守护 {{ jvmInfo.daemonThreadCount }}</div>
          </div>

          <div class="jvm-kpi-card">
            <div class="jvm-kpi-top">
              <span class="jvm-kpi-label">运行时长</span>
            </div>
            <div class="jvm-kpi-value is-compact">{{ formatUptime(jvmInfo.uptime) }}</div>
            <div class="jvm-kpi-sub">启动于 {{ formatStartTime(jvmInfo.startTime) }}</div>
          </div>
        </div>

        <div class="jvm-meta-grid">
          <div class="jvm-meta-item">
            <span class="jvm-meta-label">JDK 版本</span>
            <span class="jvm-meta-value">
              <strong class="mono-text">{{ jvmInfo.javaVersion }}</strong>
              <span v-if="jvmInfo.javaVendor" class="jvm-meta-muted">{{ jvmInfo.javaVendor }}</span>
            </span>
          </div>
          <div class="jvm-meta-item">
            <span class="jvm-meta-label">JVM 实现</span>
            <span class="jvm-meta-value">
              <span>{{ jvmInfo.vmName }}</span>
              <span v-if="jvmInfo.vmVersion" class="jvm-meta-muted mono-text">{{ jvmInfo.vmVersion }}</span>
            </span>
          </div>
          <div class="jvm-meta-item">
            <span class="jvm-meta-label">操作系统</span>
            <span class="jvm-meta-value">
              <span>{{ jvmInfo.osName }} {{ jvmInfo.osVersion }}</span>
              <span class="jvm-meta-muted mono-text">{{ jvmInfo.osArch }} · {{ jvmInfo.availableProcessors }} 核</span>
            </span>
          </div>
          <div class="jvm-meta-item">
            <span class="jvm-meta-label">时区与编码</span>
            <span class="jvm-meta-value mono-text">
              {{ jvmInfo.timezone }} · {{ jvmInfo.fileEncoding }}
            </span>
          </div>
        </div>

        <div v-if="jvmInfo.gcList?.length" class="jvm-gc-row">
          <span class="jvm-sub-label">GC 收集器</span>
          <div class="jvm-gc-pills">
            <span v-for="gc in jvmInfo.gcList" :key="gc.name" class="jvm-gc-pill">
              <span class="gc-name">{{ gc.name }}</span>
              <span class="gc-stat">{{ gc.collectionCount }} 次 · {{ gc.collectionTime }} ms</span>
            </span>
          </div>
        </div>

        <div v-if="jvmInfo.inputArguments?.length" class="jvm-args-box">
          <button type="button" class="jvm-args-toggle" @click="showJvmArgs = !showJvmArgs">
            <span>JVM 启动参数（{{ jvmInfo.inputArguments.length }} 项）</span>
            <el-icon class="jvm-args-arrow" :class="{ 'is-open': showJvmArgs }"><ArrowDown/></el-icon>
          </button>
          <div v-if="showJvmArgs" class="jvm-args-list">
            <code v-for="(arg, idx) in jvmInfo.inputArguments" :key="idx" class="jvm-arg-pill">{{ arg }}</code>
          </div>
        </div>
      </div>

      <div v-else class="jvm-empty">
        暂未获取到 JVM 运行信息，请点击右上角「刷新」重试
      </div>
    </section>
  </div>

  <el-dialog
      v-if="dialogVisible"
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="版本更新"
      width="min(560px, calc(100vw - 24px))"
      class="about-dialog">
    <div v-if="updateInfo?.update" class="update-dialog-body">
      <div class="update-hero-card">
        <span class="update-hero-icon">
          <el-icon><Top/></el-icon>
        </span>
        <div class="update-hero-copy">
          <div class="update-version-row">
            <span class="update-old-ver">v{{ currentVersion }}</span>
            <span class="update-arrow">→</span>
            <a
                class="update-new-ver"
                :href="`https://github.com/wushuo894/ani-rss/releases/tag/v${updateInfo.latest}`"
                target="_blank"
                rel="noopener noreferrer">
              v{{ updateInfo.latest }}
            </a>
            <span class="update-new-badge">NEW</span>
          </div>
          <div class="update-meta-row">
            <span class="update-meta-pill">{{ updateInfo.date }}</span>
            <span class="update-meta-pill">{{ updateInfo.formatSize }}</span>
          </div>
        </div>
      </div>

      <div class="update-notes-card">
        <div class="update-notes-head">
          <span>更新内容</span>
          <a
              class="update-release-link"
              :href="`https://github.com/wushuo894/ani-rss/releases/tag/v${updateInfo.latest}`"
              target="_blank"
              rel="noopener noreferrer">
            GitHub Release →
          </a>
        </div>
        <el-scrollbar max-height="260px" class="about-scrollbar">
          <div class="markdown-body about-markdown" v-html="md.render(updateInfo.markdownBody || '')"></div>
        </el-scrollbar>
      </div>

      <div class="update-tip-bar">
        <el-icon><InfoFilled/></el-icon>
        <span>更新依赖于 GitHub，需要良好的网络环境支持</span>
      </div>
    </div>

    <div v-else-if="updateInfo" class="about-up-to-date">
      <span class="up-to-date-icon">
        <el-icon><Check/></el-icon>
      </span>
      <div class="about-up-to-date-title">当前已是最新版本</div>
      <div class="about-up-to-date-sub">v{{ currentVersion }}</div>
    </div>
    <el-empty v-else description="检查更新失败"/>

    <template #footer>
      <div class="about-dialog-footer">
        <el-button
            bg
            text
            icon="Tickets"
            @click="openUrl('https://docs.wushuo.top/history')">
          更新历史
        </el-button>
        <div class="about-dialog-right">
          <el-button bg text @click="dialogVisible = false">取消</el-button>
          <el-button
              :disabled="!updateInfo?.update"
              icon="Top"
              type="success"
              @click="update">
            开始更新
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, onActivated, onMounted, ref, watch} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {ArrowDown, Check, InfoFilled, Top} from "@element-plus/icons-vue";
import {Book, Github, Telegram} from "@vicons/fa";

import markdownit from 'markdown-it'
import MarkdownItGitHubAlerts from 'markdown-it-github-alerts'
import 'markdown-it-github-alerts/styles/github-colors-light.css'
import 'markdown-it-github-alerts/styles/github-colors-dark-media.css'
import 'markdown-it-github-alerts/styles/github-base.css'

import {authorization} from "@/js/global.js";
import * as http from "@/js/http.js";
import {restartService, runAndWaitForRestart} from "@/js/restart.js";

const props = defineProps(['config', 'active'])
const aboutInfo = ref(null)
const currentVersion = computed(() => aboutInfo.value?.version || props.config?.version || '—')
const buildIdentity = computed(() => {
  const git = aboutInfo.value?.gitInfo ?? props.config?.gitInfo
  return [git?.branch, git?.shortCommitId].filter(Boolean).join(' ')
})

/** 本地版本和构建信息独立于更新检查加载。 */
const loadAbout = async () => {
  try {
    aboutInfo.value = (await http.about()).data
  } catch {
    // 接口层已提示请求失败，仍可显示配置里的版本。
  }
}

const md = markdownit({
  html: true,
  linkify: true
})

md.renderer.rules.link_open = (tokens, idx, options, env, self) => {
  const token = tokens[idx]
  token.attrSet('target', '_blank') // 强制添加属性
  return self.renderToken(tokens, idx, options)
}

md.use(MarkdownItGitHubAlerts)

const actionLoading = ref(false)

const stop = async (status) => {
  actionLoading.value = true
  try {
    // 重启走统一等待与刷新流程，关闭服务仅提示不刷新
    if (status === 0) {
      await restartService({
        text: '正在重启 ANI-RSS，等待服务恢复…'
      })
      return
    }
    const res = await http.shutdown()
    ElMessage.success(res.message)
  } finally {
    actionLoading.value = false
  }
}

const update = async () => {
  actionLoading.value = true
  try {
    await runAndWaitForRestart(() => http.update(), {
      text: '更新完成，正在等待 ANI-RSS 重启恢复…',
      shouldWait: (res) => !res?.message?.startsWith('更新失败')
    })
  } finally {
    actionLoading.value = false
  }
}

const updateInfo = ref(null)
const updateChecking = ref(false)

/** 页面加载时查询一次，弹窗复用这次结果。 */
const loadUpdateInfo = async () => {
  updateChecking.value = true
  try {
    const res = await http.checkUpdate(true)
    updateInfo.value = res.data
  } catch {
    updateInfo.value = null
  } finally {
    updateChecking.value = false
  }
}

const jvmInfo = ref(null)
const jvmLoading = ref(false)
const showJvmArgs = ref(false)

const loadJvmInfo = () => {
  if (jvmLoading.value) {
    return
  }
  jvmLoading.value = true
  http.jvm()
      .then(res => {
        jvmInfo.value = res.data
      })
      .catch(() => {})
      .finally(() => {
        jvmLoading.value = false
      })
}

const heapPercent = computed(() => {
  const used = jvmInfo.value?.heapUsed || 0
  const max = jvmInfo.value?.heapMax || 0
  if (max <= 0) {
    return 0
  }
  return Math.round((used / max) * 100)
})

const heapToneClass = computed(() => {
  if (heapPercent.value >= 85) {
    return 'is-danger'
  }
  if (heapPercent.value >= 70) {
    return 'is-warn'
  }
  return 'is-normal'
})

const formatBytes = (bytes) => {
  if (bytes === undefined || bytes === null || bytes < 0) {
    return '-'
  }
  if (bytes < 1024) {
    return `${bytes} B`
  }
  const units = ['KB', 'MB', 'GB', 'TB']
  let value = bytes / 1024
  let idx = 0
  while (value >= 1024 && idx < units.length - 1) {
    value /= 1024
    idx++
  }
  return `${value >= 100 ? value.toFixed(0) : value.toFixed(1)} ${units[idx]}`
}

const formatUptime = (ms) => {
  if (!ms || ms < 0) {
    return '0 秒'
  }
  const totalSeconds = Math.floor(ms / 1000)
  const days = Math.floor(totalSeconds / 86400)
  const hours = Math.floor((totalSeconds % 86400) / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  if (days > 0) {
    return `${days}天 ${hours}时 ${minutes}分`
  }
  if (hours > 0) {
    return `${hours}时 ${minutes}分`
  }
  if (minutes > 0) {
    return `${minutes}分 ${seconds}秒`
  }
  return `${seconds}秒`
}

const formatStartTime = (ts) => {
  if (!ts) {
    return '-'
  }
  const d = new Date(ts)
  const pad = n => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const copyDiagnosticInfo = async () => {
  if (!jvmInfo.value) {
    return
  }
  const info = jvmInfo.value
  const gcSummary = (info.gcList || [])
      .map(gc => `${gc.name}(${gc.collectionCount}次/${gc.collectionTime}ms)`)
      .join(', ')
  const lines = [
    `- **ANI-RSS**: v${currentVersion.value}${buildIdentity.value ? ` (${buildIdentity.value})` : ''}`,
    `- **JDK**: ${info.javaVersion} (${info.javaVendor})`,
    `- **JVM**: ${info.vmName} (${info.vmVersion})`,
    `- **OS**: ${info.osName} ${info.osVersion} (${info.osArch}, ${info.availableProcessors} cores)`,
    `- **Heap**: ${formatBytes(info.heapUsed)} / ${formatBytes(info.heapMax)} (${heapPercent.value}%, committed ${formatBytes(info.heapCommitted)})`,
    `- **Non-Heap**: ${formatBytes(info.nonHeapUsed)} (committed ${formatBytes(info.nonHeapCommitted)})`,
    `- **Threads**: ${info.threadCount} (peak ${info.peakThreadCount}, daemon ${info.daemonThreadCount})`,
    `- **Uptime**: ${formatUptime(info.uptime)}`,
    gcSummary ? `- **GC**: ${gcSummary}` : ''
  ].filter(Boolean).join('\n')

  try {
    await navigator.clipboard.writeText(lines)
    ElMessage.success('已复制诊断信息')
  } catch {
    const textarea = document.createElement('textarea')
    textarea.value = lines
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
    ElMessage.success('已复制诊断信息')
  }
}

onMounted(() => {
  loadAbout()
  loadUpdateInfo()
  loadJvmInfo()
})

watch(() => props.active, (active) => {
  if (active) {
    loadJvmInfo()
  }
})

onActivated(() => {
  if (props.active) {
    loadJvmInfo()
  }
})

const confirmStop = (status) => {
  const isRestart = status === 0
  ElMessageBox.confirm(
      isRestart
          ? '重启期间服务将短暂中断，完成后需重新连接，是否继续？'
          : '关闭后需要手动在宿主机或容器中重新启动服务，是否继续？',
      isRestart ? '重启服务' : '关闭服务',
      {
        confirmButtonText: isRestart ? '确认重启' : '确认关闭',
        confirmButtonClass: isRestart ? 'el-button--warning' : 'el-button--danger',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: isRestart ? 'warning' : 'error'
      }
  ).then(() => stop(status)).catch(() => {
  })
}

const confirmLogout = () => {
  ElMessageBox.confirm(
      '退出后需要重新输入账号密码登录，是否继续？',
      '退出登录',
      {
        confirmButtonText: '确认退出',
        confirmButtonClass: 'el-button--primary',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: 'info'
      }
  ).then(logout).catch(() => {
  })
}

const logout = () => {
  authorization.value = ''
  location.reload()
}

const openUrl = (url) => window.open(url, '_blank', 'noopener,noreferrer')

const dialogVisible = ref(false)
</script>

<style scoped>
.about-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.about-hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 20px;
  padding: 28px 22px 24px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background:
      radial-gradient(420px circle at 50% 0%, rgba(232, 104, 67, 0.16), transparent 68%),
      var(--el-fill-color-lighter);
}

.about-brand {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

.about-logo-wrap {
  width: 76px;
  height: 76px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 20px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: 0 10px 26px rgba(232, 104, 67, 0.2);
}

.about-logo {
  width: 54px;
  height: 54px;
  display: block;
}

.about-title-row {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.about-title-row h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 750;
  letter-spacing: -0.02em;
  color: var(--el-text-color-primary);
  line-height: 1.2;
}

.about-version-pill {
  position: absolute;
  left: calc(100% + 10px);
  top: 50%;
  transform: translateY(-50%);
  white-space: nowrap;
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
  cursor: pointer;
}

.about-tagline {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.about-links {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
}

.about-link-card {
  height: 36px;
  padding: 0 16px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 550;
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease, color 0.16s ease, background-color 0.16s ease;
}

.about-link-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
  color: var(--el-text-color-primary);
}

.about-link-icon {
  font-size: 15px;
}

.about-controls {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.about-controls-heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--app-border);
}

.about-controls-heading h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.about-controls-heading span {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.about-action-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.about-action-badge {
  width: 100%;
  display: block;
}

.about-action-btn {
  width: 100%;
  height: 40px;
  margin-left: 0 !important;
  font-weight: 550;
}

.update-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.update-hero-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid rgba(52, 211, 153, 0.28);
  background:
      radial-gradient(240px circle at 0% 0%, rgba(52, 211, 153, 0.14), transparent 70%),
      var(--el-fill-color-lighter);
}

.update-hero-icon {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  color: #34d399;
  background: rgba(52, 211, 153, 0.16);
  border: 1px solid rgba(52, 211, 153, 0.28);
}

.update-hero-copy {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.update-version-row {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 8px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  line-height: 1;
}

.update-old-ver {
  font-size: 13px;
  line-height: 1;
  color: var(--el-text-color-secondary);
}

.update-arrow {
  font-size: 13px;
  line-height: 1;
  color: var(--el-text-color-placeholder);
}

.update-new-ver {
  font-size: 15px;
  font-weight: 700;
  line-height: 1;
  color: #34d399;
  text-decoration: none;
}

.update-new-ver:hover {
  text-decoration: underline;
  text-underline-offset: 2px;
}

.update-new-badge {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 7px;
  border-radius: 999px;
  font-family: inherit;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
  letter-spacing: 0.04em;
  color: #34d399;
  background: rgba(52, 211, 153, 0.16);
}

.update-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.update-meta-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  line-height: 1;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--app-surface);
  border: 1px solid var(--app-border);
}

.update-notes-card {
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  overflow: hidden;
}

.update-notes-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  border-bottom: 1px solid var(--app-border);
  background: var(--app-surface);
  font-size: 12.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.update-release-link {
  font-size: 11.5px;
  font-weight: 550;
  color: var(--el-color-primary);
  text-decoration: none;
}

.update-release-link:hover {
  text-decoration: underline;
  text-underline-offset: 2px;
}

.about-scrollbar {
  width: 100%;
}

.about-markdown {
  max-width: 100%;
  padding: 14px 16px;
  text-align: left;
  font-size: 13px;
  line-height: 1.7;
  background: transparent !important;
}

.about-markdown :deep(> :first-child) {
  margin-top: 0;
}

.about-markdown :deep(> :last-child) {
  margin-bottom: 0;
}

.about-markdown :deep(ul),
.about-markdown :deep(ol) {
  margin: 0;
  padding-left: 1.35em;
}

.about-markdown :deep(li + li) {
  margin-top: 4px;
}

.update-tip-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  font-size: 12px;
  line-height: 1.4;
  color: var(--el-text-color-secondary);
}

.about-up-to-date {
  padding: 28px 12px 30px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.up-to-date-icon {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border: 1px solid rgba(52, 211, 153, 0.28);
  margin-bottom: 10px;
}

.about-up-to-date-title {
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.about-up-to-date-sub {
  margin-top: 6px;
  padding: 2px 10px;
  border-radius: 999px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.about-dialog-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.about-dialog-right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.about-dialog-right .el-button {
  margin-left: 0;
}

.about-jvm-heading {
  align-items: center;
}

.jvm-header-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.jvm-header-actions .el-button {
  margin-left: 0;
}

.jvm-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.jvm-kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.jvm-kpi-card {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 13px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.jvm-kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.jvm-kpi-label {
  font-size: 11.5px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.jvm-pct-pill {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.jvm-pct-pill.is-normal {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.jvm-pct-pill.is-warn {
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.14);
}

.jvm-pct-pill.is-danger {
  color: #f87171;
  background: rgba(248, 113, 113, 0.15);
}

.jvm-kpi-value {
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-primary);
  line-height: 1.25;
}

.jvm-kpi-value.is-compact {
  font-size: 14.5px;
}

.jvm-kpi-total {
  font-size: 11.5px;
  font-weight: 500;
  color: var(--el-text-color-secondary);
}

.jvm-progress-track {
  width: 100%;
  height: 4px;
  border-radius: 999px;
  background: var(--el-fill-color-light);
  overflow: hidden;
  margin-top: 2px;
}

.jvm-progress-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.25s ease;
}

.jvm-progress-fill.is-normal {
  background: var(--el-color-primary);
}

.jvm-progress-fill.is-warn {
  background: #f59e0b;
}

.jvm-progress-fill.is-danger {
  background: #f87171;
}

.jvm-kpi-sub {
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  line-height: 1.35;
}

.jvm-meta-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 12px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.jvm-meta-item {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.jvm-meta-label,
.jvm-sub-label {
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.jvm-meta-value {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12.5px;
  color: var(--el-text-color-primary);
  line-height: 1.4;
}

.jvm-meta-muted {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.mono-text {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
}

.jvm-gc-row {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 11px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.jvm-gc-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.jvm-gc-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  font-size: 11.5px;
}

.gc-name {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.gc-stat {
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.jvm-args-box {
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  overflow: hidden;
}

.jvm-args-toggle {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border: none;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.jvm-args-toggle:hover {
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-primary);
}

.jvm-args-arrow {
  transition: transform 0.2s ease;
}

.jvm-args-arrow.is-open {
  transform: rotate(180deg);
}

.jvm-args-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 10px 14px 12px;
  border-top: 1px solid var(--app-border);
}

.jvm-arg-pill {
  padding: 3px 8px;
  border-radius: 6px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
  word-break: break-all;
}

.jvm-empty {
  padding: 18px 12px;
  text-align: center;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.jvm-kpi-card.is-skeleton {
  gap: 8px;
}

.sk {
  border-radius: 6px;
  background: linear-gradient(
      90deg,
      var(--el-fill-color) 25%,
      var(--el-fill-color-light) 50%,
      var(--el-fill-color) 75%
  );
  background-size: 220% 100%;
  animation: jvm-shimmer 1.35s ease-in-out infinite;
}

.sk-label {
  width: 48px;
  height: 12px;
}

.sk-val {
  width: 92px;
  height: 18px;
}

.sk-sub {
  width: 72px;
  height: 11px;
}

@keyframes jvm-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

@media (max-width: 820px) {
  .jvm-kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .about-action-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .jvm-meta-grid {
    grid-template-columns: 1fr;
  }
}
</style>
