<template>
  <div class="oauth-page">
    <div class="oauth-card">
      <!-- 状态头部 -->
      <div class="oauth-hero">
        <div class="oauth-status-icon" :class="statusClass">
          <el-icon v-if="loading" class="is-loading"><Loading/></el-icon>
          <el-icon v-else-if="type === 'success'"><CircleCheckFilled/></el-icon>
          <el-icon v-else><CircleCloseFilled/></el-icon>
        </div>
        <div class="oauth-hero-copy">
          <h1 class="oauth-title">
            {{ loading ? '正在验证 Bangumi 授权...' : (type === 'success' ? 'Bangumi 授权成功' : 'Bangumi 授权失败') }}
          </h1>
          <p class="oauth-subtitle">
            {{ loading ? '请稍候，正在同步账号信息' : (text || (type === 'success' ? '授权已完成，现在你可以关闭此窗口' : '请返回设置页重新发起授权')) }}
          </p>
        </div>
      </div>

      <!-- 账号信息卡 -->
      <div v-if="me" class="profile-panel">
        <div class="profile-header">
          <el-avatar :size="58" :src="me?.avatar?.large" class="profile-avatar">
            {{ (me.nickname || me.username || String(me.id || 'B')).slice(0, 1).toUpperCase() }}
          </el-avatar>
          <div class="profile-identity">
            <div class="profile-name-row">
              <span class="profile-name">{{ me.nickname || me.username || me.id }}</span>
              <span v-if="me.username && me.nickname && me.username !== me.nickname" class="profile-handle">
                @{{ me.username }}
              </span>
            </div>
            <p class="profile-sign">{{ me.sign || '暂无个性签名' }}</p>
          </div>
          <span class="expire-pill" :class="me.expiresDays > 3 ? 'is-ok' : 'is-warn'">
            <el-icon><Clock/></el-icon>
            <span>剩余 {{ me.expiresDays }} 天</span>
          </span>
        </div>

        <div class="meta-grid">
          <div v-if="me.url" class="meta-item meta-item--full">
            <span class="meta-label">个人主页</span>
            <a class="meta-link" :href="me.url" target="_blank" rel="noopener noreferrer">
              <span>{{ me.url }}</span>
              <el-icon><TopRight/></el-icon>
            </a>
          </div>
          <div v-if="me.email" class="meta-item">
            <span class="meta-label">绑定邮箱</span>
            <span class="meta-value">{{ me.email }}</span>
          </div>
          <div v-if="me.regTime" class="meta-item">
            <span class="meta-label">注册日期</span>
            <span class="meta-value mono">{{ me.regTime }}</span>
          </div>
        </div>
      </div>

      <!-- 底部操作 -->
      <div class="oauth-footer">
        <span class="footer-brand">ANI-RSS · Bangumi OAuth</span>
        <div class="footer-actions">
          <el-button v-if="me?.url" text bg @click="openProfile">访问主页</el-button>
          <el-button type="primary" @click="close">关闭窗口</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue'
import {CircleCheckFilled, CircleCloseFilled, Clock, Loading, TopRight} from '@element-plus/icons-vue'
import {init} from "@/js/global.js";
import api from "@/js/api.js";
import * as http from "@/js/http.js";

const type = ref('success')
const text = ref('')
const loading = ref(false)
const me = ref(null)

const statusClass = computed(() => {
  if (loading.value) return 'is-loading'
  return type.value === 'success' ? 'is-success' : 'is-error'
})

const close = () => {
  window.close()
}

const openProfile = () => {
  if (me.value?.url) {
    window.open(me.value.url, '_blank', 'noopener,noreferrer')
  }
}

const loadMe = async () => {
  return http.meBgm()
      .then(res => {
        me.value = res.data
      });
}

const load = async (code) => {
  loading.value = true
  api.post(`api/bgm/oauth/callback?code=${code}`)
      .then(async res => {
        let {code, message} = res
        type.value = code === 200 ? 'success' : 'error'

        if (code === 200) {
          await loadMe()
        }

        text.value = message
      })
      .catch(err => {
        type.value = 'error'
        text.value = err?.message || '请求授权回调失败'
      })
      .finally(() => {
        loading.value = false
      })
}

onMounted(() => {
  const url = new URL(location.href)
  const code = url.searchParams.get('code')
  if (!code) {
    type.value = 'error'
    text.value = '缺少授权参数 code，请从设置页重新发起授权'
    return
  }
  load(code)
})

init()
</script>

<style scoped>
:global(body) {
  margin: 0;
  padding: 0;
  min-height: 100vh;
}

.oauth-page {
  min-height: 100vh;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 16px;
}

.oauth-card {
  width: min(520px, 100%);
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 24px;
  border-radius: 18px;
  background-color: var(--app-surface);
  border: 1px solid var(--app-border);
  box-shadow: var(--app-inner-highlight), var(--app-shadow);
}

.oauth-hero {
  display: flex;
  align-items: center;
  gap: 14px;
}

.oauth-status-icon {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  flex-shrink: 0;
}

.oauth-status-icon.is-success {
  color: var(--el-color-success);
  background: color-mix(in srgb, var(--el-color-success) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-success) 28%, transparent);
}

.oauth-status-icon.is-error {
  color: var(--el-color-danger);
  background: color-mix(in srgb, var(--el-color-danger) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-danger) 28%, transparent);
}

.oauth-status-icon.is-loading {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}

.oauth-hero-copy {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.oauth-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  line-height: 1.3;
  color: var(--el-text-color-primary);
}

.oauth-subtitle {
  margin: 0;
  font-size: 13px;
  line-height: 1.45;
  color: var(--el-text-color-secondary);
  word-break: break-word;
}

.profile-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
  border-radius: 14px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.profile-header {
  display: flex;
  align-items: center;
  gap: 14px;
}

.profile-avatar {
  flex-shrink: 0;
  border: 2px solid color-mix(in srgb, var(--el-color-primary) 35%, var(--app-border));
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.14);
}

.profile-identity {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.profile-name-row {
  display: flex;
  align-items: baseline;
  gap: 6px;
  flex-wrap: wrap;
}

.profile-name {
  font-size: 16px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.25;
}

.profile-handle {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.profile-sign {
  margin: 0;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.expire-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  flex-shrink: 0;
}

.expire-pill.is-ok {
  color: var(--el-color-success);
  background: color-mix(in srgb, var(--el-color-success) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-success) 26%, transparent);
}

.expire-pill.is-warn {
  color: var(--el-color-danger);
  background: color-mix(in srgb, var(--el-color-danger) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-danger) 26%, transparent);
}

.meta-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.meta-item {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.meta-item--full {
  grid-column: 1 / -1;
}

.meta-label {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.meta-value {
  font-size: 13px;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.meta-value.mono {
  font-variant-numeric: tabular-nums;
}

.meta-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: var(--el-color-primary);
  text-decoration: none;
  overflow: hidden;
  max-width: 100%;
}

.meta-link span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.meta-link:hover {
  text-decoration: underline;
}

.oauth-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 14px;
  border-top: 1px solid var(--app-border);
}

.footer-brand {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.footer-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

@media (max-width: 520px) {
  .oauth-card {
    padding: 18px;
    border-radius: 14px;
  }

  .profile-header {
    flex-wrap: wrap;
  }

  .meta-grid {
    grid-template-columns: 1fr;
  }

  .oauth-footer {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .footer-brand {
    text-align: center;
  }

  .footer-actions {
    justify-content: flex-end;
  }
}
</style>
