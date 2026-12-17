<template>
  <div class="movi-wrapper">
    <div class="movi-stage">
      <movi-player
          class="movi-app"
          :src="playItem.src"
          :controls="true"/>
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
import 'movi-player'
import {ElMessage} from "element-plus";
import iconPotPlayer from "@/icon/icon-PotPlayer.webp";
import iconVLC from "@/icon/icon-VLC.webp";
import iconIINA from "@/icon/icon-IINA.webp";
import iconMPV from "@/icon/icon-MPV.webp";
import iconInfuse from "@/icon/icon-Infuse.png";
import iconMovento from "@/icon/icon-Movento.webp";
import iconDandanPlay from "@/icon/icon-DandanPlay.webp";
import iconAnimacX from "@/icon/icon-AnimacX.webp";
import iconSenPlayer from "@/icon/icon-SenPlayer.webp";

const props = defineProps(['playItem'])

const encodeUrl = (str) => encodeURIComponent(str || '')

const externalPlayers = [
  {name: 'PotPlayer', icon: iconPotPlayer, url: item => `potplayer://${item.src}`},
  {name: 'VLC', icon: iconVLC, url: item => `vlc://${item.src}`},
  {name: 'IINA', icon: iconIINA, url: item => `iina://weblink?url=${encodeUrl(item.src)}&mpv_force-media-title=${item.name}`},
  {name: 'MPV', icon: iconMPV, url: item => `mpvplay://${item.src}&mpv_force-media-title=${item.name}`},
  {name: 'Infuse', icon: iconInfuse, url: item => `infuse://x-callback-url/play?url=${encodeUrl(item.src)}&filename=${item.name}`},
  {name: 'Movento', icon: iconMovento, url: item => `movento://x-callback-url/play?url=${encodeUrl(item.src)}&filename=${encodeUrl(item.name)}`},
  {name: '弹弹Play', icon: iconDandanPlay, url: item => `ddplay:${encodeUrl(item.src)}|filePath=${item.name}`},
  {name: 'AnimacX', icon: iconAnimacX, url: item => `anix://openVideo/${encodeUrl(item.src)}`},
  {name: 'SenPlayer', icon: iconSenPlayer, url: item => `SenPlayer://x-callback-url/play?url=${encodeUrl(item.src)}&name=${item.name}`}
]

const openUrl = (url) => {
  window.open(url)
}

const copyStreamUrl = async () => {
  if (!props.playItem?.src) {
    return
  }
  try {
    await navigator.clipboard.writeText(props.playItem.src)
    ElMessage.success('已复制播放链接')
  } catch {
    const input = document.createElement('input')
    input.value = props.playItem.src
    document.body.appendChild(input)
    input.select()
    document.execCommand('copy')
    document.body.removeChild(input)
    ElMessage.success('已复制播放链接')
  }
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
  width: 100%;
  aspect-ratio: 16 / 9;
  max-height: 62vh;
  overflow: hidden;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: #06080c;
  box-shadow: 0 14px 34px rgba(0, 0, 0, 0.38);
}

.movi-app {
  display: block;
  width: 100%;
  height: 100%;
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
