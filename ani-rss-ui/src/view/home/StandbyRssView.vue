<template>
  <AniBTView ref="aniBTRef" fill-mode @callback="mikanCallback"/>
  <MikanView ref="mikanRef" fill-mode @callback="mikanCallback"/>
  <AnimeGardenView ref="animeGardenRef" fill-mode @callback="mikanCallback"/>
  <div class="standby-rss-view">
    <el-alert v-if="!config.standbyRss" :closable="false"
              show-icon
              class="standby-alert" type="warning">
      <template #title>
        当前备用 RSS 功能并未开启，可前往 <strong>设置 - 基本设置 - RSS 设置 - 备用 RSS</strong> 启用
      </template>
    </el-alert>

    <div class="standby-toolbar">
      <div class="standby-toolbar-actions">
        <el-button type="primary" icon="Plus" size="small" @click="plus">
          手动添加
        </el-button>
        <div class="source-pills">
          <button type="button" class="source-pill" @click="mikanRef?.show(props.ani)">
            <img src="@/icon/icon-Mikan.png" alt="Mikan" class="source-icon"/>
            <span>Mikan</span>
          </button>
          <button type="button" class="source-pill" @click="aniBTShow">
            <img src="@/icon/icon-AniBT.png" alt="AniBT" class="source-icon"/>
            <span>AniBT</span>
          </button>
          <button type="button" class="source-pill" @click="animeGardenShow">
            <img src="@/icon/icon-AnimeGarden.png" alt="AnimeGarden" class="source-icon"/>
            <span>AnimeGarden</span>
          </button>
        </div>
      </div>
      <span class="standby-count">{{ standbyRss.length }} 个备用源</span>
    </div>

    <div class="standby-list-shell">
      <div v-if="!standbyRss.length" class="standby-empty">
        <div class="standby-empty-title">暂无备用 RSS 源</div>
        <div class="standby-empty-desc">点击上方「手动添加」，或从 Mikan / AniBT / AnimeGarden 快速导入</div>
      </div>

      <el-scrollbar v-else class="standby-scrollbar">
        <div class="standby-list">
          <div
              v-for="(item, index) in standbyRss"
              :key="index"
              class="standby-card"
              :class="{ 'is-editing': editIndex === index }">
            <template v-if="editIndex !== index">
              <div class="standby-card-top">
                <div class="standby-card-meta">
                  <span class="standby-rank">#{{ index + 1 }}</span>
                  <span class="standby-subgroup">{{ item.label || '未知字幕组' }}</span>
                  <span class="standby-offset-pill">偏移 {{ item.offset ?? 0 }}</span>
                </div>
                <div class="standby-card-actions">
                  <el-button
                      :disabled="index < 1"
                      bg
                      text
                      size="small"
                      icon="ArrowUpBold"
                      title="上移优先级"
                      @click="move(index, -1)"/>
                  <el-button
                      :disabled="index >= standbyRss.length - 1"
                      bg
                      text
                      size="small"
                      icon="ArrowDownBold"
                      title="下移优先级"
                      @click="move(index, 1)"/>
                  <el-button
                      bg
                      text
                      size="small"
                      icon="Edit"
                      title="编辑"
                      @click="editIndex = index"/>
                  <el-button
                      bg
                      text
                      size="small"
                      icon="Delete"
                      type="danger"
                      title="删除"
                      @click="del(index)"/>
                </div>
              </div>
              <el-tooltip :content="item.url" placement="top" :show-after="400">
                <div class="standby-url">{{ item.url }}</div>
              </el-tooltip>
            </template>

            <template v-else>
              <div class="standby-card-top">
                <div class="standby-card-meta">
                  <span class="standby-rank">#{{ index + 1 }}</span>
                  <span class="standby-editing-label">编辑备用源</span>
                </div>
                <div class="standby-card-actions">
                  <el-button
                      bg
                      text
                      size="small"
                      icon="Check"
                      type="primary"
                      @click="normalize">
                    完成
                  </el-button>
                  <el-button
                      bg
                      text
                      size="small"
                      icon="Delete"
                      type="danger"
                      @click="del(index)"/>
                </div>
              </div>

              <div class="standby-edit-grid">
                <div class="standby-edit-field">
                  <label class="standby-edit-label">字幕组</label>
                  <el-input
                      v-model:model-value="standbyRss[index].label"
                      size="small"
                      placeholder="未知字幕组"/>
                </div>
                <div class="standby-edit-field">
                  <label class="standby-edit-label">集数偏移</label>
                  <el-input-number
                      v-model:model-value="standbyRss[index].offset"
                      size="small"
                      class="full-width"/>
                </div>
                <div class="standby-edit-field span-2">
                  <label class="standby-edit-label">RSS 地址</label>
                  <el-input
                      v-model:model-value="standbyRss[index].url"
                      class="standby-mono-textarea"
                      placeholder="https://xxx.xxx"
                      type="textarea"
                      size="small"
                      :autosize="{ minRows: 2, maxRows: 4 }"/>
                </div>
              </div>
            </template>
          </div>
        </div>
      </el-scrollbar>
    </div>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from "vue";
import MikanView from "./MikanView.vue";
import AniBTView from "@/view/home/AniBTView.vue";
import AnimeGardenView from "@/view/home/AnimeGardenView.vue";
import * as http from "@/js/http.js";

const props = defineProps(['ani'])
const editIndex = ref(-1)
const aniBTRef = ref()
const mikanRef = ref()
const animeGardenRef = ref()
const config = ref({
  standbyRss: true
})

const standbyRss = computed({
  get: () => Array.isArray(props.ani.standbyRssList) ? props.ani.standbyRssList : [],
  set: value => {
    props.ani.standbyRssList = value
  }
})

onMounted(() => {
  http.config()
      .then(res => {
        config.value = res.data;
      })
})

let plus = () => {
  if (!Array.isArray(props.ani.standbyRssList)) {
    props.ani.standbyRssList = []
  }
  let object = {
    label: '未知字幕组',
    url: '',
    offset: props.ani.offset
  }
  standbyRss.value.push(object)
  editIndex.value = standbyRss.value.length - 1
  return object
}

let del = (index) => {
  editIndex.value = -1
  standbyRss.value = standbyRss.value.filter((s, i) => i !== index)
}

const normalize = () => {
  editIndex.value = -1
  standbyRss.value = standbyRss.value
      .map(it => {
        it.url = it.url.trim()
        return it;
      })
      .filter(it => it.url !== '')
}

let move = (index, offset) => {
  let v = standbyRss.value[index]
  standbyRss.value[index] = standbyRss.value[index + offset]
  standbyRss.value[index + offset] = v
}

let mikanCallback = v => {
  let {subgroup, match, url} = v

  let later = plus()
  later.url = url
  later.label = subgroup

  let newMatch = JSON.parse(match).map(s => `{{${subgroup}}}:${s}`)

  // 剔除旧的同字幕组规则
  props.ani.match = props.ani.match.filter(it => it.indexOf(`{{${subgroup}}}:`) !== 0)

  props.ani.match.push(...newMatch)

  editIndex.value = -1
}

let animeGardenShow = () => {
  let bgmUrl = props.ani.bgmUrl;
  animeGardenRef.value?.show(bgmUrl)
}

let aniBTShow = () => {
  let bgmUrl = props.ani.bgmUrl;
  aniBTRef.value?.show(bgmUrl)
}

defineExpose({normalize})
</script>

<style scoped>
.standby-rss-view {
  width: 100%;
  max-width: 100%;
  height: 500px;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  overflow: hidden;
}

.standby-alert {
  flex-shrink: 0;
}

.standby-toolbar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.standby-toolbar-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.source-pills {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.source-pill {
  height: 28px;
  padding: 0 10px 0 7px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, color 0.16s ease;
}

.source-pill:hover {
  border-color: var(--app-border-hover);
  background: var(--el-fill-color-light);
  color: var(--el-text-color-primary);
}

.source-icon {
  width: 16px;
  height: 16px;
  border-radius: 5px;
  object-fit: cover;
}

.standby-count {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.standby-list-shell {
  flex: 1;
  min-height: 0;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.standby-scrollbar {
  flex: 1;
  min-height: 0;
}

.standby-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 10px;
}

.standby-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 24px 16px;
  text-align: center;
}

.standby-empty-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.standby-empty-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.standby-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 11px 13px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.standby-card:hover {
  border-color: var(--app-border-hover);
}

.standby-card.is-editing {
  border-color: color-mix(in srgb, var(--el-color-primary) 36%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 6%, var(--el-fill-color-lighter));
}

.standby-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.standby-card-meta {
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
}

.standby-rank {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  min-width: 24px;
  padding: 0 6px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.standby-subgroup,
.standby-editing-label {
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.standby-offset-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 550;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--app-surface);
  border: 1px solid var(--app-border);
}

.standby-card-actions {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.standby-card-actions .el-button {
  margin-left: 0;
}

.standby-url {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11.5px;
  line-height: 1.45;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding: 6px 9px;
  border-radius: 7px;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
}

.standby-edit-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 150px;
  gap: 10px 12px;
}

.standby-edit-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.standby-edit-field.span-2 {
  grid-column: span 2;
}

.standby-edit-label {
  font-size: 11px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.standby-mono-textarea :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.5;
}

@media (max-width: 600px) {
  .standby-edit-grid {
    grid-template-columns: 1fr;
  }

  .standby-edit-field.span-2 {
    grid-column: auto;
  }
}
</style>
