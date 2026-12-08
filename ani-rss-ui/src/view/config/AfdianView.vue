<template>
  <div class="afdian-page">
    <section class="afdian-hero" :class="{ 'is-donated': props.config['verifyExpirationTime'] && !props.config['tryOut'] }">
      <div class="afdian-hero-main">
        <div class="afdian-status-row">
          <span class="afdian-status-label">捐赠状态</span>
          <template v-if="props.config['tryOut']">
            <span v-if="props.config['verifyExpirationTime']" class="status-pill is-trial">
              <el-icon><Timer/></el-icon>
              <span>试用中 · 过期时间 {{ timestampToDate(props.config['expirationTime']) }}</span>
            </span>
            <span v-else class="status-pill is-expired">
              <span>试用已过期</span>
            </span>
          </template>
          <template v-else>
            <span v-if="props.config['verifyExpirationTime']" class="status-pill is-active">
              <el-icon><Mug/></el-icon>
              <span>已捐赠</span>
            </span>
            <span v-else class="status-pill is-idle">
              <span>未捐赠</span>
            </span>
          </template>
        </div>
        <h3 class="afdian-title">
          {{ props.config['verifyExpirationTime'] && !props.config['tryOut'] ? '感谢您的捐赠支持 🎁' : '支持 ANI-RSS 持续维护' }}
        </h3>
        <p class="afdian-subtitle">
          {{
            props.config['verifyExpirationTime'] && !props.config['tryOut']
                ? '您的支持让项目得以持续迭代与优化，所有捐赠专属特性已为您解锁。'
                : '如果 ANI-RSS 为您的追番体验带来了便利，欢迎通过爱发电请作者喝杯咖啡。'
          }}
        </p>
      </div>
      <a
          class="afdian-cta"
          href="https://ifdian.net/a/wushuo894"
          target="_blank"
          rel="noopener noreferrer"
          title="前往爱发电支持">
        <img :src="support_aifadian" alt="在爱发电支持我">
      </a>
    </section>

    <section class="afdian-perks">
      <div class="afdian-perks-header">
        <h4>捐赠后解锁</h4>
        <span class="afdian-perks-hint">
          {{ props.config['verifyExpirationTime'] ? '已生效' : '激活后立即可用' }}
        </span>
      </div>
      <div class="afdian-perk-list">
        <div
            v-for="perk in perks"
            :key="perk.title"
            class="afdian-perk-item"
            :class="{ 'is-unlocked': props.config['verifyExpirationTime'] }">
          <div class="afdian-perk-icon">
            <el-icon>
              <CircleCheck v-if="props.config['verifyExpirationTime']"/>
              <Star v-else/>
            </el-icon>
          </div>
          <div class="afdian-perk-copy">
            <div class="afdian-perk-title">{{ perk.title }}</div>
            <div class="afdian-perk-desc">{{ perk.desc }}</div>
          </div>
          <span class="afdian-perk-badge" :class="{ 'is-unlocked': props.config['verifyExpirationTime'] }">
            {{ props.config['verifyExpirationTime'] ? '已解锁' : '待解锁' }}
          </span>
        </div>
      </div>
    </section>

    <section v-if="!props.config['verifyExpirationTime']" class="afdian-activate">
      <div class="afdian-activate-heading">
        <h4>激活捐赠</h4>
        <p>已经捐赠？输入您的爱发电订单号即可验证并解锁。</p>
      </div>
      <div class="afdian-input-row">
        <el-input
            v-model.trim="props.config.outTradeNo"
            class="afdian-input"
            placeholder="请输入爱发电订单号"
            clearable
            @keydown.enter="verifyNo">
          <template #prefix>
            <el-icon class="el-input__icon">
              <EditPen/>
            </el-icon>
          </template>
        </el-input>
        <el-button
            :loading="verifyNoLoading"
            type="primary"
            @click="verifyNo">
          验证激活
        </el-button>
      </div>
    </section>
  </div>
</template>

<script setup>
import {ref} from "vue";
import support_aifadian from "@/icon/support_aifadian.svg";
import {ElMessage} from "element-plus";
import {CircleCheck, EditPen, Mug, Star, Timer} from "@element-plus/icons-vue";
import * as http from "@/js/http.js";

const perks = [
  {
    title: 'Mikan / AnimeGarden 番剧列表显示评分',
    desc: '在搜索与浏览番剧资源时直接展示 Bangumi 评分，选番更直观'
  }
]

const timestampToDate = (timestamp) => {
  const date = new Date(timestamp);

  const year = date.getFullYear();
  const month = (date.getMonth() + 1).toString().padStart(2, '0');
  const day = date.getDate().toString().padStart(2, '0');
  const hours = date.getHours().toString().padStart(2, '0');
  const minutes = date.getMinutes().toString().padStart(2, '0');
  const seconds = date.getSeconds().toString().padStart(2, '0');

  return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`;
}

const verifyNoLoading = ref(false)

const verifyNo = () => {
  verifyNoLoading.value = true
  http.verifyNo({
    outTradeNo: props.config.outTradeNo,
  }).then(res => {
    ElMessage.success(res.message)
    props.config['expirationTime'] = res.data
    props.config['verifyExpirationTime'] = true
    props.config['tryOut'] = false
  }).finally(() => {
    verifyNoLoading.value = false
  })
}

const props = defineProps(['config'])
</script>

<style scoped>
.afdian-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.afdian-hero {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 20px 22px;
  border-radius: 12px;
  border: 1px solid rgba(148, 108, 230, 0.24);
  background:
      radial-gradient(360px circle at 100% 0%, rgba(148, 108, 230, 0.2), transparent 68%),
      radial-gradient(280px circle at 0% 100%, rgba(52, 211, 153, 0.08), transparent 68%),
      var(--el-fill-color-lighter);
}

.afdian-hero.is-donated {
  border-color: rgba(52, 211, 153, 0.26);
  background:
      radial-gradient(380px circle at 0% 0%, rgba(52, 211, 153, 0.16), transparent 66%),
      radial-gradient(360px circle at 100% 100%, rgba(148, 108, 230, 0.18), transparent 68%),
      var(--el-fill-color-lighter);
}

.afdian-hero-main {
  min-width: 0;
  flex: 1;
}

.afdian-status-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.afdian-status-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
}

.status-pill.is-active {
  color: #34d399;
  background: rgba(52, 211, 153, 0.15);
  border: 1px solid rgba(52, 211, 153, 0.3);
}

.status-pill.is-trial {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}

.status-pill.is-expired {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
  border: 1px solid rgba(251, 191, 36, 0.28);
}

.status-pill.is-idle {
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.afdian-title {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.015em;
  color: var(--el-text-color-primary);
  line-height: 1.35;
}

.afdian-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}

.afdian-cta {
  flex-shrink: 0;
  display: inline-flex;
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 8px 22px rgba(148, 108, 230, 0.28);
  transition: transform 0.2s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.2s ease;
}

.afdian-cta:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 28px rgba(148, 108, 230, 0.4);
}

.afdian-cta img {
  display: block;
  height: 54px;
  width: auto;
}

.afdian-perks,
.afdian-activate {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.afdian-perks-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.afdian-perks-header h4,
.afdian-activate-heading h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.afdian-perks-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.afdian-perk-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.afdian-perk-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.afdian-perk-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.13);
}

.afdian-perk-item.is-unlocked .afdian-perk-icon {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.afdian-perk-copy {
  min-width: 0;
  flex: 1;
}

.afdian-perk-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  line-height: 1.4;
}

.afdian-perk-desc {
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}

.afdian-perk-badge {
  flex-shrink: 0;
  height: 22px;
  padding: 0 9px;
  display: inline-flex;
  align-items: center;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.afdian-perk-badge.is-unlocked {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border-color: rgba(52, 211, 153, 0.28);
}

.afdian-activate-heading p {
  margin: 4px 0 12px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}

.afdian-input-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.afdian-input {
  max-width: 340px;
}

@media (max-width: 700px) {
  .afdian-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 16px;
  }

  .afdian-cta img {
    height: 48px;
  }

  .afdian-perk-item {
    align-items: flex-start;
  }

  .afdian-input-row {
    flex-direction: column;
    align-items: stretch;
  }

  .afdian-input {
    max-width: none;
  }
}
</style>
