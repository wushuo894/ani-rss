<template>
  <PlayStartView ref="playStartRef"/>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      width="min(760px, calc(100vw - 24px))"
      :title="ani.title">
    <div class="playlist-wrap">
      <el-skeleton :loading="listLoading" animated>
        <template #template>
          <div class="episode-grid">
            <div v-for="idx in 6" :key="idx" class="episode-card is-skeleton">
              <div class="episode-info">
                <el-skeleton-item variant="text" class="sk-ep-title"/>
                <el-skeleton-item variant="text" class="sk-ep-meta"/>
              </div>
              <el-skeleton-item variant="circle" class="sk-ep-play"/>
            </div>
          </div>
          <div class="playlist-footer">
            <el-skeleton-item variant="text" class="sk-ep-count"/>
            <el-skeleton-item variant="button" class="sk-ep-close"/>
          </div>
        </template>
        <template #default>
          <template v-if="list.length">
            <el-scrollbar max-height="60vh" class="playlist-scrollbar">
              <div class="episode-grid">
                <article
                    v-for="(it, index) in list"
                    :key="it.title || index"
                    class="episode-card"
                    role="button"
                    tabindex="0"
                    @click="playStartShow(it)"
                    @keydown.enter="playStartShow(it)">
                  <div class="episode-info">
                    <el-tooltip :content="it.title" placement="top">
                      <div class="episode-title">{{ it.title }}</div>
                    </el-tooltip>
                    <div class="episode-meta">
                      <span>{{ it.formatSize }}</span>
                      <span class="episode-dot">·</span>
                      <span>{{ it.lastModifyFormat }}</span>
                    </div>
                  </div>
                  <span class="episode-play-btn" aria-hidden="true">
                    <el-icon><VideoPlay/></el-icon>
                  </span>
                </article>
              </div>
            </el-scrollbar>
            <div class="playlist-footer">
              <span class="playlist-count">共 <strong>{{ list.length }}</strong> 项</span>
              <el-button bg text size="small" icon="Close" @click="dialogVisible = false">关闭</el-button>
            </div>
          </template>

          <div v-else class="playlist-empty">
            <div class="playlist-empty-icon">
              <el-icon><VideoPlay/></el-icon>
            </div>
            <div class="playlist-empty-title">暂无可播放剧集</div>
            <div class="playlist-empty-desc">未下载集数或 Docker 路径映射存在问题</div>
          </div>
        </template>
      </el-skeleton>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import {VideoPlay} from "@element-plus/icons-vue";
import PlayStartView from "./PlayStartView.vue";
import {fromNow} from "@/js/format.js";
import * as http from "@/js/http.js";

const dialogVisible = ref(false)
const listLoading = ref(false)
const list = ref([])

const ani = ref({})
const playStartRef = ref()

const playStartShow = (it) => {
  playStartRef.value?.show(JSON.parse(JSON.stringify(it)))
}

const show = (it) => {
  ani.value = it
  listLoading.value = true
  list.value = []
  dialogVisible.value = true
  http.playList(it)
      .then(res => {
        list.value = res.data.map(item => ({
          ...item,
          lastModifyFormat: fromNow(item['lastModify'])
        }))
      })
      .finally(() => {
        listLoading.value = false
      })
}

defineExpose({
  show
})
</script>

<style scoped>
.playlist-wrap {
  display: flex;
  flex-direction: column;
}

.playlist-scrollbar :deep(.el-scrollbar__view) {
  padding: 2px 6px 6px 2px;
}

.episode-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.episode-card {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 14px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: transform 0.18s ease, border-color 0.18s ease, background-color 0.18s ease;
}

.episode-card:hover {
  transform: translateY(-2px);
  border-color: color-mix(in srgb, var(--el-color-primary) 36%, transparent);
  background: var(--el-fill-color-light);
}

.episode-info {
  min-width: 0;
  flex: 1;
}

.episode-title {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.4;
  color: var(--el-text-color-primary);
}

.episode-meta {
  margin-top: 5px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.episode-dot {
  opacity: 0.5;
}

.episode-play-btn {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  transition: background-color 0.18s ease, color 0.18s ease, transform 0.18s ease;
}

.episode-card:hover .episode-play-btn {
  color: #ffffff;
  background: var(--el-color-primary);
  transform: scale(1.06);
}

.playlist-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 12px;
  margin-top: 10px;
  border-top: 1px solid var(--app-border);
}

.playlist-count {
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.playlist-count strong {
  color: var(--el-text-color-primary);
}

.playlist-empty {
  min-height: 220px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 6px;
}

.playlist-empty-icon {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  color: #f87171;
  background: rgba(248, 113, 113, 0.12);
  border: 1px solid rgba(248, 113, 113, 0.24);
  margin-bottom: 4px;
}

.playlist-empty-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.playlist-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.episode-card.is-skeleton {
  cursor: default;
  pointer-events: none;
}

.sk-ep-title {
  width: 78%;
  height: 15px;
  display: block;
}

.sk-ep-meta {
  width: 48%;
  height: 11px;
  margin-top: 8px;
  display: block;
}

.sk-ep-play {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
}

.sk-ep-count {
  width: 56px;
  height: 14px;
}

.sk-ep-close {
  width: 60px;
  height: 24px;
  border-radius: 6px;
}

@media (max-width: 600px) {
  .episode-grid {
    grid-template-columns: 1fr;
  }
}
</style>
