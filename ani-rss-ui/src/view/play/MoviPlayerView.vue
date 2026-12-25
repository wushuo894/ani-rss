<template>
  <div class="movi-wrapper">
    <div v-if="playerInstalled && pluginState !== 'error'" class="movi-stage" v-loading="pluginState === 'loading'">
      <ani-player
          v-if="pluginState === 'ready'"
          class="movi-app"
          :src="playItem.src"
          :poster="playItem.thumbUrl || undefined"/>
    </div>

    <div v-else class="player-plugin-guide">
      <div class="guide-icon">
        <el-icon><VideoPlay/></el-icon>
      </div>
      <div class="guide-title">
        {{ pluginState === 'error' ? '播放器插件加载失败' : '需要安装网页播放器插件' }}
      </div>
      <div class="guide-desc">
        {{
          pluginState === 'error'
              ? '未能从 /player/ani-player.js 加载播放器，请确认已安装兼容版本的播放器插件并重启 ANI-RSS。'
              : '在线播放功能已拆分为独立插件（内置 movi-player、libass 与中文字体，支持 MKV / ASS 双语与特效字幕），您也可以直接使用下方外部播放器观看。'
        }}
      </div>
      <div class="guide-actions">
        <el-button type="primary" round icon="Box" @click="goPluginMarket">
          前往插件市场安装
        </el-button>
        <el-button v-if="pluginState === 'error'" round bg text icon="Refresh" @click="loadPlayerPlugin(true)">
          重新加载
        </el-button>
      </div>
    </div>

    <div class="external-bar">
      <div class="external-bar-header">
        <span class="external-bar-title">外部播放器</span>
        <el-button size="small" bg text icon="CopyDocument" @click="copyStreamUrl">
          复制播放链接
        </el-button>
      </div>
      <div class="external-player-list">
        <button
            v-for="player in externalPlayers"
            :key="player.name"
            type="button"
            class="external-player-chip"
            @click="openUrl(player.url(playItem))">
          <img :alt="player.name" class="player-icon" :src="player.icon"/>
          <span>{{ player.name }}</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import {ref, watch} from "vue";
import {useRouter} from "vue-router";
import {useClipboard} from "@vueuse/core";
import {ElMessage} from "element-plus";
import {VideoPlay} from "@element-plus/icons-vue";
import {getBaseUrl} from "@/js/global.js";
import iconAniKino from "@/icon/icon-AniKino.svg";
import iconPotPlayer from "@/icon/icon-PotPlayer.webp";
import iconVLC from "@/icon/icon-VLC.webp";
import iconIINA from "@/icon/icon-IINA.webp";
import iconMPV from "@/icon/icon-MPV.webp";
import iconInfuse from "@/icon/icon-Infuse.png";
import iconDandanPlay from "@/icon/icon-DandanPlay.webp";
import iconAnimacX from "@/icon/icon-AnimacX.webp";
import iconSenPlayer from "@/icon/icon-SenPlayer.webp";

const props = defineProps({
  playItem: {
    type: Object,
    required: true
  },
  playerInstalled: {
    type: Boolean,
    default: false
  }
})

const router = useRouter()
const pluginState = ref('idle')

let loadedPluginPromise = null

const loadPlayerPlugin = async (force = false) => {
  if (!props.playerInstalled) {
    pluginState.value = 'missing'
    return
  }
  if (customElements.get('ani-player')) {
    pluginState.value = 'ready'
    return
  }
  pluginState.value = 'loading'
  try {
    if (force || !loadedPluginPromise) {
      const entryUrl = new URL('player/ani-player.js', getBaseUrl()).href
      loadedPluginPromise = import(/* @vite-ignore */ entryUrl)
    }
    await loadedPluginPromise
    if (!customElements.get('ani-player')) {
      throw new Error('ani-player custom element not registered')
    }
    pluginState.value = 'ready'
  } catch {
    loadedPluginPromise = null
    pluginState.value = 'error'
  }
}

watch(() => props.playerInstalled, () => {
  void loadPlayerPlugin()
}, {immediate: true})

const goPluginMarket = () => {
  router.push({path: '/settings', query: {tab: 'plugin'}})
}

const encodeUrl = (str) => encodeURIComponent(str || '')

const externalPlayers = [
  {name: 'AniKino', icon: iconAniKino, url: item => `anikino://play?url=${encodeUrl(item.src)}&title=${encodeUrl(item.name || item.title)}`},
  {name: 'PotPlayer', icon: iconPotPlayer, url: item => `potplayer://${item.src}`},
  {name: 'VLC', icon: iconVLC, url: item => `vlc://${item.src}`},
  {name: 'IINA', icon: iconIINA, url: item => `iina://weblink?url=${encodeUrl(item.src)}&mpv_force-media-title=${item.name}`},
  {name: 'MPV', icon: iconMPV, url: item => `mpvplay://${item.src}&mpv_force-media-title=${item.name}`},
  {name: 'Infuse', icon: iconInfuse, url: item => `infuse://x-callback-url/play?url=${encodeUrl(item.src)}&filename=${item.name}`},
  {name: '弹弹Play', icon: iconDandanPlay, url: item => `ddplay:${encodeUrl(item.src)}|filePath=${item.name}`},
  {name: 'AnimacX', icon: iconAnimacX, url: item => `anix://openVideo/${encodeUrl(item.src)}`},
  {name: 'SenPlayer', icon: iconSenPlayer, url: item => `SenPlayer://x-callback-url/play?url=${encodeUrl(item.src)}&name=${item.name}`}
]

const openUrl = (url) => {
  window.open(url)
}

const {copy} = useClipboard({legacy: true})

const copyStreamUrl = async () => {
  if (!props.playItem?.src) {
    return
  }
  await copy(props.playItem.src)
  ElMessage.success('已复制播放链接')
}
</script>

<style scoped>
.movi-wrapper {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.movi-stage {
  position: relative;
  width: min(100%, calc(68vh * 16 / 9));
  margin: 0 auto;
  aspect-ratio: 16 / 9;
  overflow: hidden;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: #06080c;
  box-shadow: 0 14px 34px rgba(0, 0, 0, 0.38);
}

.movi-app {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
}

.player-plugin-guide {
  padding: 40px 24px;
  border-radius: 12px;
  border: 1px dashed var(--app-border);
  background: var(--el-fill-color-lighter);
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 10px;
}

.guide-icon {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}

.guide-title {
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.guide-desc {
  max-width: 540px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--el-text-color-secondary);
}

.guide-actions {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 10px;
}

.external-bar {
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.external-bar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}

.external-bar-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.external-player-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.external-player-chip {
  height: 32px;
  padding: 0 11px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: transform 0.15s ease, border-color 0.15s ease, background-color 0.15s ease, color 0.15s ease;
}

.external-player-chip:hover {
  transform: translateY(-1px);
  border-color: color-mix(in srgb, var(--el-color-primary) 36%, transparent);
  background: var(--app-surface-hover);
  color: var(--el-text-color-primary);
}

.player-icon {
  width: 16px;
  height: 16px;
  border-radius: 4px;
  object-fit: contain;
}
</style>
