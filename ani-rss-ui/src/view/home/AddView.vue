<template>
  <BatchAdditionView ref="batchAdditionRef" v-model="batchAdditionDialogVisible" :items="[]" type="other"
                     @done="batchDone"/>
  <AnimeGardenView ref="animeGardenRef"/>
  <AniBTView ref="aniBTRef"/>
  <MikanView ref="mikanRef"/>
  <BgmView ref="bgmRef" @callback="bgmCallback"/>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      class="add-subscription-dialog"
      title="添加订阅"
      width="min(640px, calc(100vw - 24px))"
      :close-on-click-modal="!rssButtonLoading"
      :close-on-press-escape="!rssButtonLoading"
      :show-close="!rssButtonLoading">
    <div class="add-source-step">
      <div class="source-switcher" role="tablist" aria-label="订阅源类型">
        <button
            v-for="source in rssSources"
            :key="source.name"
            type="button"
            class="source-tab-card"
            :class="{ 'is-active': activeName === source.name }"
            @click="activeName = source.name">
          <img :src="source.icon" :alt="source.label" class="source-tab-icon"/>
          <span class="source-tab-label">{{ source.label }}</span>
        </button>
        <button
            type="button"
            class="source-tab-card"
            :class="{ 'is-active': activeName === 'other' }"
            @click="activeName = 'other'">
          <span class="source-tab-glyph">
            <el-icon><Link/></el-icon>
          </span>
          <span class="source-tab-label">其他</span>
        </button>
      </div>

      <div v-if="activeSource" class="source-card">
        <div class="source-heading">
          <div class="source-identity">
            <div class="source-icon-wrap">
              <img :src="activeSource.icon" :alt="activeSource.label" class="source-icon"/>
            </div>
            <div>
              <h3>{{ activeSource.label }}</h3>
              <p class="source-subtitle">RSS 订阅 · 支持直接浏览并选取番剧字幕组</p>
            </div>
          </div>
          <el-button
              type="primary"
              plain
              size="small"
              icon="Search"
              :disabled="rssButtonLoading"
              @click="activeSource.open">
            浏览 {{ activeSource.label }}
          </el-button>
        </div>

        <el-form class="source-form" label-position="top" @submit.prevent>
          <el-form-item label="RSS 地址">
            <el-input
                v-model="ani.url"
                class="source-textarea"
                resize="none"
                :autosize="{ minRows: 3, maxRows: 5 }"
                :disabled="rssButtonLoading"
                :placeholder="activeSource.placeholder"
                type="textarea"/>
          </el-form-item>
        </el-form>

        <el-alert
            :closable="false"
            show-icon
            title="请使用单个番剧与字幕组的 RSS，聚合订阅集中更新时可能出现遗漏。"
            type="info"/>
      </div>

      <div v-else class="source-card">
        <el-form class="source-form" label-position="top" @submit.prevent>
          <el-form-item label="番剧名称">
            <div class="title-search-row">
              <el-input
                  v-model="ani.title"
                  :disabled="rssButtonLoading"
                  placeholder="输入番剧名并点击右侧搜索 Bangumi"/>
              <el-tooltip content="搜索 Bangumi" placement="top">
                <el-button
                    aria-label="搜索 Bangumi"
                    type="primary"
                    plain
                    icon="Search"
                    :disabled="rssButtonLoading"
                    @click="bgmRef?.show(ani.title)"/>
              </el-tooltip>
            </div>
          </el-form-item>
          <el-form-item label="Bangumi 地址">
            <el-input
                v-model="ani.bgmUrl"
                class="source-mono-input"
                :disabled="rssButtonLoading"
                placeholder="https://bgm.tv/subject/123456"/>
          </el-form-item>
          <el-form-item label="RSS 地址">
            <el-input
                v-model="ani.url"
                class="source-textarea"
                resize="none"
                :autosize="{ minRows: 3, maxRows: 5 }"
                :disabled="rssButtonLoading"
                placeholder="https://example.com/anime.xml"
                type="textarea"/>
          </el-form-item>
        </el-form>
        <el-alert
            :closable="false"
            show-icon
            title="含有磁力链接的 RSS 不支持 Aria2。"
            type="warning"/>
      </div>

      <div class="action">
        <el-button bg text icon="Close" :disabled="rssButtonLoading" @click="dialogVisible = false">
          取消
        </el-button>
        <el-button :loading="rssButtonLoading" type="primary" @click="getRss">
          <span>下一步</span>
          <el-icon class="el-icon--right"><ArrowRight/></el-icon>
        </el-button>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from "vue";
import {ElMessage} from "element-plus";
import {ArrowRight, Link} from "@element-plus/icons-vue";
import MikanView from "./MikanView.vue";
import BgmView from "./BgmView.vue";
import BatchAdditionView from './BatchAdditionView.vue'
import {aniData} from "@/js/ani.js";
import AniBTView from "@/view/home/AniBTView.vue";
import {useLocalStorage} from "@vueuse/core";
import AnimeGardenView from "@/view/home/AnimeGardenView.vue";
import mikanIcon from "@/icon/icon-Mikan.png";
import aniBTIcon from "@/icon/icon-AniBT.png";
import animeGardenIcon from "@/icon/icon-AnimeGarden.png";

const aniBTRef = ref()
const mikanRef = ref()
const animeGardenRef = ref()
const bgmRef = ref()
const batchAdditionRef = ref()
const batchAdditionDialogVisible = ref(false)

const rssSources = [
  {
    name: 'mikan',
    label: 'Mikan',
    icon: mikanIcon,
    placeholder: 'https://mikanani.me/RSS/Bangumi?bangumiId=xxx&subgroupid=xxx',
    open: () => mikanRef.value?.show()
  },
  {
    name: 'ani-bt',
    label: 'AniBT',
    icon: aniBTIcon,
    placeholder: 'https://anibt.net/rss/anime.xml?bgmId=xxx&groupSlug=xxx',
    open: () => aniBTRef.value?.show()
  },
  {
    name: 'anime-garden',
    label: 'AnimeGarden',
    icon: animeGardenIcon,
    placeholder: 'https://api.animes.garden/feed.xml?subject=xxx&fansub=xxx',
    open: () => animeGardenRef.value?.show()
  }
]

const dialogVisible = ref(false)
const ani = ref(aniData)
const rssButtonLoading = ref(false)
const activeName = useLocalStorage('add-active-name', 'mikan')

const activeSource = computed(() => rssSources.find(item => item.name === activeName.value) || null)

// 手动 RSS 也交给统一弹窗串行加载并确认，不再进入 AddView 内部的第二步。
const getRss = async () => {
  if (activeName.value === 'other') {
    if (!ani.value.bgmUrl) {
      ElMessage.error('请选择在 Bangumi 中所对应的番剧')
      return
    }
  }
  ani.value.type = activeName.value
  batchAdditionDialogVisible.value = true
  await batchAdditionRef.value?.openRequests([JSON.parse(JSON.stringify(ani.value))])
}

const show = () => {
  ani.value = JSON.parse(JSON.stringify(aniData))
  dialogVisible.value = true
  rssButtonLoading.value = false
}

const bgmCallback = it => {
  ani.value.title = it['name_cn'] ? it['name_cn'] : it['name']
  ani.value.bgmUrl = it.url
}

const batchDone = () => {
  window.$reLoadList?.()
}

defineExpose({show})
</script>

<style scoped>
.add-source-step {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.source-switcher {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.source-tab-card {
  height: 44px;
  padding: 0 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 550;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, color 0.16s ease;
}

.source-tab-card:hover {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
  color: var(--el-text-color-primary);
}

.source-tab-card.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  border-color: color-mix(in srgb, var(--el-color-primary) 40%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 11%, transparent);
}

.source-tab-icon {
  width: 20px;
  height: 20px;
  border-radius: 5px;
  object-fit: cover;
  flex-shrink: 0;
}

.source-tab-glyph {
  width: 20px;
  height: 20px;
  border-radius: 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  background: var(--el-fill-color-light);
  flex-shrink: 0;
}

.source-tab-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-card {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.source-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--app-border);
}

.source-identity {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
}

.source-icon-wrap {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  padding: 4px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  display: flex;
  align-items: center;
  justify-content: center;
}

.source-icon {
  width: 100%;
  height: 100%;
  border-radius: 6px;
  object-fit: cover;
}

.source-identity h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.3;
  color: var(--el-text-color-primary);
}

.source-subtitle {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.source-form :deep(.el-form-item) {
  margin-bottom: 14px;
}

.source-form :deep(.el-form-item__label) {
  height: auto;
  padding-bottom: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.4;
}

.source-textarea :deep(.el-textarea__inner),
.source-mono-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
}

.title-search-row {
  width: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 38px;
  gap: 8px;
}

.title-search-row :deep(.el-button) {
  width: 38px;
  padding: 0;
  margin: 0;
}

.source-card :deep(.el-alert) {
  border-radius: 10px;
}

.action {
  width: 100%;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 14px;
  border-top: 1px solid var(--app-border);
}

.action :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 600px) {
  .source-switcher {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .source-heading {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
