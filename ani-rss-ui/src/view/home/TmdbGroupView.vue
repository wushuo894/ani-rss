<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="选择 TMDB 剧集组"
      width="min(520px, calc(100vw - 24px))">
    <div class="tmdb-group-shell">
      <div v-if="loading" class="tmdb-skeleton-list">
        <div v-for="idx in 4" :key="idx" class="tmdb-skeleton-card">
          <span class="sk sk-title"/>
          <div class="sk-row">
            <span class="sk sk-tag"/>
            <span class="sk sk-meta"/>
          </div>
        </div>
      </div>

      <div v-else-if="!groupList.length" class="tmdb-empty">
        <div class="tmdb-empty-title">暂无可用剧集组</div>
        <div class="tmdb-empty-desc">当前 TMDB 条目未配置自定义剧集分组</div>
      </div>

      <el-scrollbar v-else max-height="min(56vh, 420px)" class="tmdb-scrollbar">
        <div class="tmdb-group-list">
          <article
              v-for="group in groupList"
              :key="group.id"
              class="tmdb-group-card"
              :class="{ 'is-selected': props.ani?.tmdb?.tmdbGroupId === group.id }"
              role="button"
              tabindex="0"
              @click="select(group)"
              @keydown.enter="select(group)">
            <div class="tmdb-card-top">
              <div class="tmdb-card-title-row">
                <a
                    class="tmdb-card-title"
                    :href="`https://www.themoviedb.org/tv/${props.ani.tmdb['id']}/episode_group/${group.id}`"
                    target="_blank"
                    rel="noopener noreferrer"
                    @click.stop>
                  {{ group.name }}
                </a>
                <span v-if="props.ani?.tmdb?.tmdbGroupId === group.id" class="tmdb-selected-pill">
                  已选择
                </span>
              </div>
              <el-button
                  size="small"
                  :type="props.ani?.tmdb?.tmdbGroupId === group.id ? 'primary' : 'default'"
                  :plain="props.ani?.tmdb?.tmdbGroupId === group.id"
                  bg
                  text
                  icon="Check"
                  @click.stop="select(group)">
                {{ props.ani?.tmdb?.tmdbGroupId === group.id ? '当前' : '选择' }}
              </el-button>
            </div>

            <div class="tmdb-card-meta">
              <span class="tmdb-meta-type">{{ group['typeName'] }}</span>
              <div class="tmdb-meta-stats">
                <span class="tmdb-stat-pill">{{ group['groupCount'] }} 组</span>
                <span class="tmdb-stat-pill">{{ group['episodeCount'] }} 集</span>
              </div>
            </div>
          </article>
        </div>
      </el-scrollbar>
    </div>

    <template #footer>
      <div class="tmdb-group-footer">
        <el-button
            v-if="props.ani?.tmdb?.tmdbGroupId"
            bg
            text
            type="danger"
            size="small"
            @click="clearGroup">
          清除剧集组
        </el-button>
        <span v-else class="tmdb-footer-hint">点击卡片即可应用对应剧集组</span>
        <el-button bg text size="small" icon="Close" @click="dialogVisible = false">关闭</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {ref} from "vue";
import * as http from "@/js/http.js";

let dialogVisible = ref(false)
let groupList = ref([])
let loading = ref(false)

let show = () => {
  loading.value = true
  dialogVisible.value = true
  http.getThemoviedbGroup(props.ani)
      .then(res => {
        groupList.value = res.data || []
      })
      .finally(() => {
        loading.value = false
      })
}

let select = (group) => {
  props.ani.tmdb['tmdbGroupId'] = group.id
  dialogVisible.value = false
}

let clearGroup = () => {
  props.ani.tmdb['tmdbGroupId'] = ''
  dialogVisible.value = false
}

defineExpose({show})
let props = defineProps(['ani'])
</script>

<style scoped>
.tmdb-group-shell {
  min-height: 220px;
  display: flex;
  flex-direction: column;
}

.tmdb-scrollbar {
  flex: 1;
  padding-right: 4px;
}

.tmdb-group-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 2px 2px 4px;
}

.tmdb-group-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease, background-color 0.16s ease;
}

.tmdb-group-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
}

.tmdb-group-card.is-selected {
  border-color: color-mix(in srgb, var(--el-color-primary) 42%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 9%, var(--el-fill-color-lighter));
}

.tmdb-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.tmdb-card-title-row {
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
}

.tmdb-card-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-decoration: none;
  transition: color 0.15s ease;
}

.tmdb-card-title:hover {
  color: var(--el-color-primary);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.tmdb-selected-pill {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 650;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 15%, transparent);
}

.tmdb-card-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.tmdb-meta-type {
  display: inline-flex;
  align-items: center;
  height: 21px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  color: #34d399;
  background: rgba(52, 211, 153, 0.13);
}

.tmdb-meta-stats {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.tmdb-stat-pill {
  display: inline-flex;
  align-items: center;
  height: 21px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 550;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--app-surface);
  border: 1px solid var(--app-border);
}

.tmdb-skeleton-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.tmdb-skeleton-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 13px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.sk-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sk {
  border-radius: 6px;
  background: linear-gradient(
      90deg,
      var(--el-fill-color) 25%,
      var(--el-fill-color-light) 50%,
      var(--el-fill-color) 75%
  );
  background-size: 220% 100%;
  animation: tmdb-shimmer 1.35s ease-in-out infinite;
}

.sk-title {
  width: 55%;
  height: 15px;
}

.sk-tag {
  width: 64px;
  height: 18px;
}

.sk-meta {
  width: 96px;
  height: 18px;
}

@keyframes tmdb-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

.tmdb-empty {
  flex: 1;
  min-height: 220px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  text-align: center;
}

.tmdb-empty-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.tmdb-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.tmdb-group-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.tmdb-footer-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
