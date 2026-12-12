<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      width="min(390px, calc(100vw - 32px))"
      title="Bangumi 评分">
    <div class="bgm-rate-body">
      <div v-if="ani.title" class="bgm-rate-anime" :title="ani.title">
        {{ ani.title }}
      </div>

      <el-skeleton :loading="loading" animated class="bgm-rate-skeleton">
        <template #template>
          <div class="bgm-rate-hero">
            <el-skeleton-item variant="h1" class="sk-rate-num"/>
            <el-skeleton-item variant="rect" class="sk-rate-pill"/>
          </div>
          <div class="bgm-rate-stars-box">
            <el-skeleton-item variant="rect" class="sk-rate-stars"/>
          </div>
          <div class="bgm-rate-footer">
            <el-skeleton-item variant="button" class="sk-rate-btn"/>
            <el-skeleton-item variant="button" class="sk-rate-btn"/>
          </div>
        </template>
        <template #default>
          <div class="bgm-rate-hero">
            <div class="bgm-rate-score" :class="{ 'is-empty': !ani.score }">
              <span class="bgm-rate-num">{{ ani.score > 0 ? ani.score : '--' }}</span>
              <span v-if="ani.score > 0" class="bgm-rate-max">/ 10</span>
            </div>
            <span class="bgm-rate-pill" :class="{ 'is-active': ani.score > 0 }">
              {{ ani.score > 0 ? texts[ani.score - 1] : '点击下方星级进行评分' }}
            </span>
          </div>

          <div class="bgm-rate-stars-box">
            <el-rate
                v-model="ani.score"
                :max="10"
                :min="0"
                :disabled="saving"
                :colors="['#fbbf24', '#fbbf24', '#f59e0b']"/>
          </div>

          <div class="bgm-rate-footer">
            <el-button :icon="Ban" type="danger" plain :loading="saving" :disabled="!ani.score" @click="clearRate">
              清空评分
            </el-button>
            <el-button :icon="Save" type="primary" :loading="saving" @click="setRate(ani)">
              保存评分
            </el-button>
          </div>
        </template>
      </el-skeleton>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {Ban, Save} from "@vicons/fa";
import {ElMessage} from "element-plus";
import * as http from "@/js/http.js";

const texts = ref([
  '不忍直视 1 (请谨慎评价)', '很差 2', '差 3', '较差 4', '不过不失 5',
  '还行 6', '推荐 7', '力荐 8', '神作 9', '超神作 10 (请谨慎评价)'
])

const dialogVisible = ref(false)

const ani = ref({
  score: 0
})

const loading = ref(false)
const saving = ref(false)

const show = (v) => {
  ani.value = JSON.parse(JSON.stringify(v))
  ani.value.score = 0

  const tmpAni = JSON.parse(JSON.stringify(ani.value))
  tmpAni.score = null

  rate(tmpAni)

  dialogVisible.value = true
}

const clearRate = () => {
  ani.value.score = 0
  saving.value = true
  http.rate(ani.value)
      .then(res => {
        ani.value.score = res.data
      })
      .finally(() => {
        saving.value = false
      })
}

const rate = (v) => {
  loading.value = true
  http.rate(v)
      .then(res => {
        ani.value.score = res.data
      })
      .finally(() => {
        loading.value = false
      })
}

const setRate = (v) => {
  saving.value = true
  http.setRate(v)
      .then(res => {
        ani.value.score = res.data

        const message = res.message
        if (message) {
          ElMessage.success(message)
        }
      })
      .finally(() => {
        saving.value = false
      })
}

defineExpose({show})
</script>

<style scoped>
.bgm-rate-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.bgm-rate-anime {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.bgm-rate-hero {
  width: 100%;
  padding: 16px 14px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background:
      radial-gradient(240px circle at 50% 0%, rgba(251, 191, 36, 0.14), transparent 72%),
      var(--el-fill-color-lighter);
}

.bgm-rate-score {
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  font-variant-numeric: tabular-nums;
  color: #fbbf24;
}

.bgm-rate-score.is-empty {
  color: var(--el-text-color-placeholder);
}

.bgm-rate-num {
  font-size: 34px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.02em;
}

.bgm-rate-max {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.bgm-rate-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.bgm-rate-pill.is-active {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
  border-color: rgba(251, 191, 36, 0.28);
}

.bgm-rate-stars-box {
  width: 100%;
  padding: 10px 8px;
  display: flex;
  justify-content: center;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.bgm-rate-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.bgm-rate-footer :deep(.el-button) {
  flex: 1;
  margin-left: 0;
}

.bgm-rate-skeleton {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.sk-rate-num {
  width: 72px;
  height: 34px;
  border-radius: 8px;
}

.sk-rate-pill {
  width: 140px;
  height: 22px;
  border-radius: 999px;
}

.sk-rate-stars {
  width: 240px;
  height: 24px;
  border-radius: 6px;
}

.sk-rate-btn {
  flex: 1;
  height: 32px;
  border-radius: 8px;
}
</style>
