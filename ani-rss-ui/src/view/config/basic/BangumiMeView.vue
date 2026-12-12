<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      width="min(520px, calc(100vw - 32px))"
      title="查看授权状态">
    <div class="bgm-me-content">
      <el-skeleton :loading="loading" animated>
        <template #template>
          <div class="bgm-profile">
            <section class="bgm-hero">
              <div class="bgm-avatar-wrap">
                <el-skeleton-item variant="circle" class="sk-bgm-avatar"/>
              </div>
              <div class="bgm-identity sk-bgm-identity">
                <el-skeleton-item variant="h3" class="sk-bgm-name"/>
                <el-skeleton-item variant="text" class="sk-bgm-sign"/>
                <el-skeleton-item variant="text" class="sk-bgm-url"/>
              </div>
              <el-skeleton-item variant="rect" class="sk-bgm-expiry"/>
            </section>
            <section class="bgm-info-grid">
              <div class="bgm-info-item">
                <el-skeleton-item variant="text" class="sk-bgm-label"/>
                <el-skeleton-item variant="text" class="sk-bgm-value"/>
              </div>
              <div class="bgm-info-item">
                <el-skeleton-item variant="text" class="sk-bgm-label"/>
                <el-skeleton-item variant="text" class="sk-bgm-value"/>
              </div>
            </section>
            <div class="bgm-footer">
              <el-skeleton-item variant="button" class="sk-bgm-btn"/>
              <el-skeleton-item variant="button" class="sk-bgm-btn is-short"/>
            </div>
          </div>
        </template>
        <template #default>
          <el-alert
              v-if="errorMessage"
              :title="errorMessage"
              type="error"
              show-icon
              :closable="false"
              class="bgm-error-alert"/>

          <div v-else-if="me.username || me.id" class="bgm-profile">
            <section class="bgm-hero">
              <div class="bgm-avatar-wrap">
                <el-avatar :src="me.avatar?.large" :size="64" class="bgm-avatar"/>
              </div>
              <div class="bgm-identity">
                <div class="bgm-name-row">
                  <h3 class="bgm-name">{{ me.nickname || me.username || me.id }}</h3>
                  <span v-if="me.nickname && me.username && me.nickname !== me.username" class="bgm-handle">
                    @{{ me.username }}
                  </span>
                </div>
                <p class="bgm-sign">{{ me.sign || '暂无个人签名' }}</p>
                <a
                    v-if="me.url"
                    class="bgm-home-link"
                    :href="me.url"
                    target="_blank"
                    rel="noopener noreferrer">
                  {{ me.url }}
                </a>
              </div>
              <div class="bgm-expiry-pill" :class="me.expiresDays > 3 ? 'is-valid' : 'is-expiring'">
                <span class="bgm-expiry-dot"/>
                <span>剩余 {{ me.expiresDays }} 天</span>
              </div>
            </section>

            <section class="bgm-info-grid">
              <div class="bgm-info-item">
                <span class="bgm-info-label">绑定邮箱</span>
                <span class="bgm-info-value" :title="me.email">{{ me.email || '-' }}</span>
              </div>
              <div class="bgm-info-item">
                <span class="bgm-info-label">注册日期</span>
                <span class="bgm-info-value is-tabular">{{ me.regTime || '-' }}</span>
              </div>
            </section>

            <div class="bgm-footer">
              <el-button
                  v-if="me.url"
                  type="primary"
                  plain
                  size="small"
                  icon="Link"
                  @click="openHome">
                打开 Bangumi 主页
              </el-button>
              <el-button size="small" bg text icon="Close" @click="dialogVisible = false">
                关闭
              </el-button>
            </div>
          </div>
        </template>
      </el-skeleton>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import * as http from "@/js/http.js";

const me = ref({
  avatar: {
    large: "https://lain.bgm.tv/pic/user/l/icon.jpg",
    medium: "https://lain.bgm.tv/r/200/pic/user/l/icon.jpg",
    small: "https://lain.bgm.tv/r/100/pic/user/l/icon.jpg"
  },
  sign: "",
  url: "https://bgm.tv/user/wushuo",
  username: "",
  nickname: "",
  id: 0,
  userGroup: 10,
  regTime: "2022-05-27T15:35:45+08:00",
  email: "xxxx@xx.com",
  timeOffset: 8,
  expiresDays: 6
})

const errorMessage = ref('')
const dialogVisible = ref(false)
const loading = ref(false)

const openHome = () => {
  if (me.value.url) {
    window.open(me.value.url, '_blank', 'noopener,noreferrer')
  }
}

const show = () => {
  errorMessage.value = ''
  dialogVisible.value = true
  loading.value = true
  http.meBgm()
      .then(res => {
        me.value = res.data
      })
      .catch(err => {
        errorMessage.value = err.message
      })
      .finally(() => {
        loading.value = false
      })
}

defineExpose({show})
</script>

<style scoped>
.bgm-me-content {
  width: 100%;
  min-height: 180px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.bgm-error-alert {
  border-radius: 10px;
}

.bgm-profile {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.bgm-hero {
  position: relative;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 20px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background:
      radial-gradient(280px circle at 0% 0%, rgba(240, 145, 153, 0.2), transparent 68%),
      radial-gradient(240px circle at 100% 100%, color-mix(in srgb, var(--el-color-primary) 14%, transparent), transparent 68%),
      var(--el-fill-color-lighter);
}

.bgm-avatar-wrap {
  flex-shrink: 0;
  padding: 3px;
  border-radius: 50%;
  border: 1px solid rgba(240, 145, 153, 0.42);
  background: var(--app-surface);
  box-shadow: 0 6px 18px rgba(240, 145, 153, 0.2);
}

.bgm-avatar {
  display: block;
}

.bgm-identity {
  min-width: 0;
  flex: 1;
}

.bgm-name-row {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px;
}

.bgm-name {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.bgm-handle {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.bgm-sign {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
  overflow-wrap: anywhere;
}

.bgm-home-link {
  display: inline-block;
  max-width: 100%;
  margin-top: 5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  color: var(--el-color-primary);
  text-decoration: none;
}

.bgm-home-link:hover {
  text-decoration: underline;
  text-underline-offset: 2px;
}

.bgm-expiry-pill {
  flex-shrink: 0;
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.bgm-expiry-pill.is-valid {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border: 1px solid rgba(52, 211, 153, 0.28);
}

.bgm-expiry-pill.is-expiring {
  color: #f87171;
  background: rgba(248, 113, 113, 0.15);
  border: 1px solid rgba(248, 113, 113, 0.3);
}

.bgm-expiry-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.bgm-info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.bgm-info-item {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.bgm-info-label {
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.bgm-info-value {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 550;
  color: var(--el-text-color-primary);
}

.bgm-info-value.is-tabular {
  font-variant-numeric: tabular-nums;
}

.bgm-footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.bgm-footer :deep(.el-button + .el-button) {
  margin-left: 0;
}

.sk-bgm-avatar {
  width: 64px;
  height: 64px;
  display: block;
}

.sk-bgm-identity {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sk-bgm-name {
  width: 120px;
  height: 18px;
}

.sk-bgm-sign {
  width: 78%;
  height: 12px;
}

.sk-bgm-url {
  width: 150px;
  height: 11px;
}

.sk-bgm-expiry {
  width: 82px;
  height: 24px;
  border-radius: 999px;
  flex-shrink: 0;
  align-self: flex-start;
}

.sk-bgm-label {
  width: 56px;
  height: 11px;
}

.sk-bgm-value {
  width: 75%;
  height: 14px;
  margin-top: 2px;
}

.sk-bgm-btn {
  width: 124px;
  height: 24px;
  border-radius: 6px;
}

.sk-bgm-btn.is-short {
  width: 60px;
}

@media (max-width: 560px) {
  .bgm-hero {
    flex-direction: column;
    align-items: flex-start;
  }

  .bgm-info-grid {
    grid-template-columns: 1fr;
  }
}
</style>
