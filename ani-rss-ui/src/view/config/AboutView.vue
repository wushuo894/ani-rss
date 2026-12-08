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
                :content="`${props.config.gitInfo.branch} ${props.config.gitInfo.shortCommitId}`"
                placement="top">
              <span class="about-version-pill">v{{ props.config.version }}</span>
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
        <el-badge :hidden="!about.update" class="about-action-badge" value="new">
          <el-button
              :loading="about.version.length < 1"
              class="about-action-btn"
              icon="Top"
              type="success"
              plain
              @click="dialogVisible = true">
            {{ about.update ? '发现新版本' : '检查更新' }}
          </el-button>
        </el-badge>
        <PopconfirmView title="你确定重启吗?" @confirm="stop(0)">
          <template #reference>
            <el-button class="about-action-btn" icon="RefreshRight" type="warning" plain>重启服务</el-button>
          </template>
        </PopconfirmView>
        <PopconfirmView title="你确定关闭吗?" @confirm="stop(1)">
          <template #reference>
            <el-button class="about-action-btn" icon="SwitchButton" type="danger" plain>关闭服务</el-button>
          </template>
        </PopconfirmView>
        <PopconfirmView title="你确定要退出吗?" @confirm="logout">
          <template #reference>
            <el-button class="about-action-btn" icon="Back" plain>退出登录</el-button>
          </template>
        </PopconfirmView>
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
      width="min(560px, calc(100vw - 32px))"
      class="about-dialog">
    <div v-if="about.update">
      <div>
        <SettingsItem label="版本号">
          <el-link type="primary" :href="`https://github.com/wushuo894/ani-rss/releases/tag/v${about.latest}`"
                   target="_blank">
            v{{ about.latest }}
          </el-link>
        </SettingsItem>
        <SettingsItem label="发布时间">
          {{ about.date }}
        </SettingsItem>
        <SettingsItem label="大小">
          {{ about['formatSize'] }}
        </SettingsItem>
        <SettingsItem label="更新内容">
          <el-scrollbar class="about-scrollbar" :always="true">
            <div class="markdown-body about-markdown" v-html="md.render(about.markdownBody)"></div>
            <el-alert
                show-icon
                :closable="false"
                class="about-alert"
                title="更新依赖于 Github，需要网络环境支持"
                type="info"
            />
          </el-scrollbar>
        </SettingsItem>
      </div>
    </div>
    <div v-else class="about-up-to-date">
      <div class="about-up-to-date-title">当前已是最新版本</div>
      <div class="about-up-to-date-sub">v{{ props.config.version }}</div>
    </div>
    <div class="flex about-dialog-footer">
      <el-button bg text icon="Tickets"
                 @click="openUrl('https://docs.wushuo.top/history')"
                 type="primary">
        更新历史
      </el-button>
      <div class="flex about-dialog-right">
        <el-button :disabled="!about.update" icon="Check"
                   type="success" @click="update">
          开始更新
        </el-button>
        <el-button icon="Close" @click="dialogVisible = false">取消</el-button>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import SettingsItem from "@/view/custom/SettingsItem.vue";
import {onMounted, ref} from "vue";
import {ElMessage} from "element-plus";
import PopconfirmView from "@/view/custom/PopconfirmView.vue";
import {Book, Github, Telegram} from "@vicons/fa";

import markdownit from 'markdown-it'
import MarkdownItGitHubAlerts from 'markdown-it-github-alerts'
import 'markdown-it-github-alerts/styles/github-colors-light.css'
import 'markdown-it-github-alerts/styles/github-colors-dark-media.css'
import 'markdown-it-github-alerts/styles/github-base.css'

import {authorization} from "@/js/global.js";
import * as http from "@/js/http.js";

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

const stop = (status) => {
  actionLoading.value = true
  http.stop(status)
      .then(res => {
        ElMessage.success(res.message)
        setTimeout(() => {
          authorization.value = ''
          location.reload()
        }, 5000)
      })
      .finally(() => {
        actionLoading.value = false
      })
}

const update = async () => {
  const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

  actionLoading.value = true
  http.update()
      .then(async res => {
        ElMessage.success(res.message)
        for (let i = 0; i < 24; i++) {
          await sleep(5000)
          try {
            const pingRes = await http.ping()
            if (pingRes.code === 200) {
              authorization.value = ''
              location.reload()
              return
            }
          } catch {
          }
        }
        ElMessage.error("重启时遇到错误")
      })
      .finally(() => {
        actionLoading.value = false
      })
}

const about = ref({
  'version': '',
  'latest': '',
  'update': false,
  'markdownBody': ''
})

onMounted(() => {
  http.about()
      .then(res => {
        about.value = res.data
      })
})

const logout = () => {
  authorization.value = ''
  location.reload()
}

const openUrl = (url) => window.open(url, '_blank', 'noopener,noreferrer')

const dialogVisible = ref(false)
const props = defineProps(['config'])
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

.about-up-to-date {
  padding: 28px 12px 32px;
  text-align: center;
}

.about-up-to-date-title {
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.about-up-to-date-sub {
  margin-top: 6px;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.about-scrollbar {
  width: 100%;
  margin-bottom: 12px;
  max-height: 360px;
}

.about-markdown {
  max-width: 100%;
}

.about-alert {
  margin-top: 8px;
}

.about-dialog-footer {
  width: 100%;
  margin-top: 12px;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.about-dialog-right {
  gap: 8px;
}

@media (max-width: 760px) {
  .about-action-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
