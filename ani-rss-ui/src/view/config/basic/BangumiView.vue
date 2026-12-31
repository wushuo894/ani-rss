<template>
  <BangumiMeView ref="bangumiMeRef"/>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="basic-block-title">接口与授权方式</div>
      <div class="field-grid">
        <div class="basic-field">
          <label class="basic-field-label">Bangumi API 地址</label>
          <el-input v-model:model-value="props.config['bgmApi']"
                    class="full-width mono-input"
                    placeholder="https://api.bgm.tv"/>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">Token 获取方式</label>
          <div class="mode-pills" role="radiogroup" aria-label="Token 获取方式">
            <button
                type="button"
                class="mode-pill"
                :class="{ 'is-active': props.config['bgmTokenType'] === 'INPUT' }"
                @click="props.config['bgmTokenType'] = 'INPUT'">
              手动输入
            </button>
            <button
                type="button"
                class="mode-pill"
                :class="{ 'is-active': props.config['bgmTokenType'] === 'AUTO' }"
                @click="props.config['bgmTokenType'] = 'AUTO'">
              自动获取 (OAuth)
            </button>
          </div>
        </div>
      </div>
    </section>

    <section v-if="props.config['bgmTokenType'] === 'INPUT'" class="basic-block">
      <div class="basic-block-title">手动配置 Token</div>
      <div class="basic-field">
        <label class="basic-field-label">Access Token</label>
        <el-input
            v-model="props.config.bgmToken"
            class="full-width mono-input"
            show-password
            placeholder="ABCDEFGHIJKLMNOPQRS"/>
        <div class="basic-desc">
          你可以在
          <el-link
              type="primary"
              class="inline-link"
              href="https://next.bgm.tv/demo/access-token"
              target="_blank">
            https://next.bgm.tv/demo/access-token
          </el-link>
          生成一个 Access Token
        </div>
      </div>
    </section>

    <section v-if="props.config['bgmTokenType'] === 'AUTO'" class="basic-block">
      <div class="basic-block-title">OAuth 自动授权</div>
      <div class="field-grid">
        <div class="basic-field">
          <label class="basic-field-label">App ID</label>
          <el-input
              v-model="props.config['bgmAppID']"
              class="full-width mono-input"
              placeholder="bgm123456789"/>
        </div>

        <div class="basic-field">
          <label class="basic-field-label">App Secret</label>
          <el-input
              v-model="props.config['bgmAppSecret']"
              class="full-width mono-input"
              show-password
              placeholder="abcdefghijklm"/>
        </div>

        <div class="basic-field span-2">
          <label class="basic-field-label">回调地址</label>
          <div class="redirect-row">
            <el-input v-model="props.config['bgmRedirectUri']" class="full-width mono-input"/>
            <el-button bg icon="Refresh" title="重置为当前站点回调地址" @click="setRedirectUri">
              重置
            </el-button>
          </div>
        </div>
      </div>

      <div class="oauth-footer mt-14">
        <div class="basic-desc">
          自动获取可实现 Token 自动续期，请先前往
          <el-link
              class="inline-link"
              type="primary"
              target="_blank"
              href="https://bgm.tv/dev/app">
            Bangumi 开发者平台
          </el-link>
          创建应用
        </div>
        <div class="oauth-actions">
          <el-button bg
                     type="primary"
                     :disabled="!props.config.bgmAppSecret || !props.config.bgmAppID || !props.config.bgmRedirectUri"
                     @click="start"
                     :loading="loading">
            获取授权
          </el-button>
          <el-button
              bg
              type="success"
              @click="bangumiMeRef?.show">
            查看授权状态
          </el-button>
        </div>
      </div>
    </section>

    <div class="bgm-tip-bar">
      <span class="basic-desc">配置 Bangumi Token 后，可在 Emby / Jellyfin 观影时自动同步观看进度</span>
      <el-link type="primary"
               class="doc-link"
               href="https://docs.wushuo.top/config/basic/other#emby-webhook"
               target="_blank">
        支持自动点格子 →
      </el-link>
    </div>
  </div>
</template>

<script setup>
import BangumiMeView from "./BangumiMeView.vue";
import {inject, onMounted, ref} from "vue";
import {ElMessage} from "element-plus";
import {getBaseUrl} from "@/js/global.js";

let bangumiMeRef = ref()

let props = defineProps(['config'])

let setRedirectUri = () => {
  props.config['bgmRedirectUri'] = `${getBaseUrl()}bgm-oauth-callback`
}

onMounted(() => {
  if (props.config['bgmRedirectUri']) {
    return
  }
  setRedirectUri()
})

const loading = ref(false)
const saveConfig = inject('saveConfig')

/**
 * 先保存 OAuth 应用信息，再在新窗口授权，原窗口保留当前设置页签。
 */
const start = async () => {
  // 在点击事件内打开窗口，避免等待保存后被浏览器拦截。
  const popup = window.open('about:blank', '_blank')
  if (!popup) {
    ElMessage.warning('请允许此站点打开弹出窗口后重试')
    return
  }
  popup.opener = null
  const url = new URL('https://bgm.tv/oauth/authorize')
  url.searchParams.set('client_id', props.config.bgmAppID)
  url.searchParams.set('response_type', 'code')
  url.searchParams.set('redirect_uri', props.config.bgmRedirectUri)

  loading.value = true
  try {
    if (await saveConfig()) {
      popup.location.replace(url.href)
    } else {
      popup.close()
    }
  } catch (error) {
    popup.close()
    throw error
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.basic-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.basic-block {
  padding: 14px 16px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.basic-block-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.field-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.basic-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.basic-field.span-2 {
  grid-column: span 2;
}

.basic-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.basic-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}

.inline-link {
  margin: 0 2px;
  font-size: 11px;
  vertical-align: baseline;
}

.doc-link {
  font-size: 12px;
  flex-shrink: 0;
}

.mode-pills {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.mode-pill {
  height: 28px;
  padding: 0 10px;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.mode-pill:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.mode-pill.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.redirect-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.oauth-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

.oauth-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.bgm-tip-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.mt-14 {
  margin-top: 14px;
}

@media (max-width: 720px) {
  .field-grid {
    grid-template-columns: 1fr;
  }

  .basic-field.span-2 {
    grid-column: auto;
  }
}
</style>
