<template>
  <div class="notification-page">
    <section class="notification-block">
      <div class="notification-block-heading">
        <div>
          <div class="notification-title-row">
            <h4>通知渠道</h4>
            <span class="notification-count">
              已启用 {{ enabledCount }} / {{ totalCount }}
            </span>
          </div>
          <p>
            {{
              sortMode
                  ? '按住卡片拖动即可调整顺序，完成后请保存设置'
                  : '点击任意卡片即可编辑推送参数，支持同时启用多个通知渠道'
            }}
          </p>
        </div>
        <div class="notification-block-actions">
          <el-button
              :icon="sortMode ? Check : Sort"
              :type="sortMode ? 'success' : 'default'"
              :plain="sortMode"
              size="small"
              :disabled="!sortMode && totalCount < 2"
              @click="toggleSortMode">
            {{ sortMode ? '完成排序' : '排序' }}
          </el-button>
          <el-button
              v-if="!sortMode"
              icon="Plus"
              type="primary"
              size="small"
              @click="add"
              :loading="addLoading">
            添加通知
          </el-button>
        </div>
      </div>

      <div v-if="!totalCount" class="notification-empty">
        <div class="notification-empty-title">暂无通知渠道</div>
        <div class="notification-empty-desc">点击右上角「添加通知」配置 Telegram、邮箱、Emby 刷新等渠道</div>
      </div>

      <TransitionGroup
          v-else
          ref="gridRef"
          name="notification-sort"
          tag="div"
          class="notification-grid"
          :class="{ 'is-sort-mode': sortMode, 'is-dragging': draggingIndex !== -1 }">
        <div
            v-for="(it, idx) in props.config['notificationConfigList']"
            :key="getItemKey(it)"
            :data-sort-idx="idx"
            class="notification-card"
            :class="{
              'is-enabled': it['enable'],
              'is-disabled': !it['enable'],
              'is-sort-mode': sortMode,
              'is-drag-placeholder': draggingIndex === idx
            }"
            role="button"
            tabindex="0"
            @click="onCardClick(it)"
            @keydown.enter="onCardClick(it)"
            @pointerdown="onPointerDown($event, idx)">
          <div class="notification-card-top">
            <div class="notification-card-heading">
              <span v-if="sortMode" class="notification-drag-handle" aria-hidden="true">
                <svg viewBox="0 0 16 16" width="14" height="14" fill="currentColor">
                  <circle cx="5.5" cy="3.5" r="1.25"/>
                  <circle cx="10.5" cy="3.5" r="1.25"/>
                  <circle cx="5.5" cy="8" r="1.25"/>
                  <circle cx="10.5" cy="8" r="1.25"/>
                  <circle cx="5.5" cy="12.5" r="1.25"/>
                  <circle cx="10.5" cy="12.5" r="1.25"/>
                </svg>
              </span>
              <el-tooltip v-else :content="it['enable'] ? '已启用' : '已禁用'" placement="top">
                <span
                    class="notification-status"
                    :class="{ 'is-enabled': it['enable'] }"
                    role="img"
                    :aria-label="it['enable'] ? '已启用' : '已禁用'"/>
              </el-tooltip>
              <el-tooltip :disabled="sortMode" :content="resolveCardLabel(it)" placement="top">
                <p class="notification-card-title">
                  {{ resolveCardLabel(it) }}
                </p>
              </el-tooltip>
            </div>
            <div v-if="sortMode" class="notification-sort-controls" @click.stop @pointerdown.stop>
              <span class="notification-sort-index">#{{ idx + 1 }}</span>
              <el-button
                  circle
                  text
                  size="small"
                  :icon="ArrowUp"
                  :disabled="idx === 0"
                  aria-label="上移"
                  @click="moveItem(idx, idx - 1)"/>
              <el-button
                  circle
                  text
                  size="small"
                  :icon="ArrowDown"
                  :disabled="idx === totalCount - 1"
                  aria-label="下移"
                  @click="moveItem(idx, idx + 1)"/>
            </div>
            <div v-else @click.stop>
              <el-dropdown trigger="click">
                <el-button
                    circle
                    icon="MoreFilled"
                    text
                    size="small"
                    class="notification-more-button"
                    aria-label="通知操作"/>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item @click="toggleNotification(it)">
                      <el-text type="warning" v-if="it['enable']">
                        <el-icon><SwitchButton/></el-icon>
                        禁用
                      </el-text>
                      <el-text type="success" v-else>
                        <el-icon><SwitchButton/></el-icon>
                        启用
                      </el-text>
                    </el-dropdown-item>
                    <el-dropdown-item @click="notificationConfigRef?.show(it)">
                      <el-text type="primary">
                        <el-icon><Edit/></el-icon>
                        编辑
                      </el-text>
                    </el-dropdown-item>
                    <el-dropdown-item @click="del(it)" divided>
                      <el-text type="danger">
                        <el-icon><Delete/></el-icon>
                        删除
                      </el-text>
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </div>
          <div class="notification-card-bottom">
            <el-text line-clamp="1" size="small" class="notification-card-text" truncated>
              {{ it['comment'] ? it['comment'] : '无备注' }}
            </el-text>
            <span class="notification-state-badge" :class="{ 'is-enabled': it['enable'] }">
              {{ it['enable'] ? '启用' : '停用' }}
            </span>
          </div>
        </div>
      </TransitionGroup>

      <!-- 拖动中的悬浮预览卡片，不复用 .notification-card 避免继承 transform 过渡导致不跟手 -->
      <Teleport to="body">
        <div
            v-if="dragPreview"
            ref="dragPreviewRef"
            class="notification-drag-preview"
            :class="{ 'is-enabled': dragPreview.item['enable'], 'is-disabled': !dragPreview.item['enable'] }"
            :style="dragPreviewStyle">
          <div class="notification-card-top">
            <div class="notification-card-heading">
              <span class="notification-drag-handle" aria-hidden="true">
                <svg viewBox="0 0 16 16" width="14" height="14" fill="currentColor">
                  <circle cx="5.5" cy="3.5" r="1.25"/>
                  <circle cx="10.5" cy="3.5" r="1.25"/>
                  <circle cx="5.5" cy="8" r="1.25"/>
                  <circle cx="10.5" cy="8" r="1.25"/>
                  <circle cx="5.5" cy="12.5" r="1.25"/>
                  <circle cx="10.5" cy="12.5" r="1.25"/>
                </svg>
              </span>
              <p class="notification-card-title">
                {{ resolveCardLabel(dragPreview.item) }}
              </p>
            </div>
            <span class="notification-sort-index">#{{ draggingIndex + 1 }}</span>
          </div>
          <div class="notification-card-bottom">
            <span class="notification-card-text notification-preview-text">
              {{ dragPreview.item['comment'] ? dragPreview.item['comment'] : '无备注' }}
            </span>
            <span class="notification-state-badge" :class="{ 'is-enabled': dragPreview.item['enable'] }">
              {{ dragPreview.item['enable'] ? '启用' : '停用' }}
            </span>
          </div>
        </div>
      </Teleport>
    </section>

    <section class="notification-block notification-template-block">
      <el-collapse>
        <el-collapse-item name="template">
          <template #title>
            <div class="template-collapse-title">
              <span>通知模板</span>
              <span class="template-collapse-hint">自定义推送消息格式与变量</span>
            </div>
          </template>
          <el-input
              v-model="props.config['notificationTemplate']"
              class="template-textarea"
              resize="none"
              :autosize="{ minRows: 3, maxRows: 8 }"
              placeholder="${text}"
              type="textarea"/>
          <div class="flex notification-template-link">
            <el-link type="primary" href="https://docs.wushuo.top/config/notification" target="_blank">
              查看通知模板示例 →
            </el-link>
          </div>
        </el-collapse-item>
      </el-collapse>
    </section>
  </div>
  <NotificationConfigView ref="notificationConfigRef" v-model:config="props.config"/>
</template>

<script setup>
import NotificationConfigView from "./NotificationConfigView.vue";
import {computed, onBeforeUnmount, onMounted, ref, shallowRef, watch} from "vue";

import {getLabel} from "@/js/notification-type.js";
import {ArrowDown, ArrowUp, Check, Delete, Edit, Sort, SwitchButton} from "@element-plus/icons-vue";
import {newNotification, notificationPlugins} from "@/js/http.js";

const addLoading = ref(false)
const notificationConfigRef = ref()
const notificationPluginMap = ref({})
const gridRef = ref()
const dragPreviewRef = ref()
const sortMode = ref(false)
const draggingIndex = ref(-1)
const dragPreview = shallowRef(null)
const props = defineProps(['config'])

// 使用 WeakMap 为每条通知配置分配稳定 key，确保 TransitionGroup 位移动画正常且不污染配置对象
const itemKeyMap = new WeakMap()
let itemKeySeq = 1
const getItemKey = item => {
  if (!item || typeof item !== 'object') {
    return String(item)
  }
  let key = itemKeyMap.get(item)
  if (!key) {
    key = `notify-${itemKeySeq++}`
    itemKeyMap.set(item, key)
  }
  return key
}

const dragPreviewStyle = computed(() => {
  if (!dragPreview.value) {
    return {}
  }
  const {x, y, width, height} = dragPreview.value
  return {
    width: `${width}px`,
    height: `${height}px`,
    transform: `translate3d(${x}px, ${y}px, 0) scale(1.02)`
  }
})

let activePointerId = null
let activeCaptureEl = null
let pointerOffsetX = 0
let pointerOffsetY = 0
let lastSwapTime = 0

// 按当前列表顺序同步每一项的执行顺序 sort（从 1 开始），与后端 NotificationUtil 排序一致
const syncSortOrder = () => {
  const list = props.config['notificationConfigList']
  if (!Array.isArray(list)) {
    return
  }
  list.forEach((item, index) => {
    if (item && typeof item === 'object') {
      item.sort = index + 1
    }
  })
}

// 首次加载配置列表时，按已有 sort 升序对齐，兼容旧配置中手动设置的执行顺序
const sortListBySavedOrder = () => {
  const list = props.config['notificationConfigList']
  if (!Array.isArray(list) || list.length < 2) {
    return
  }
  list.sort((a, b) => Number(a?.sort ?? 10) - Number(b?.sort ?? 10))
}

watch(
    () => props.config['notificationConfigList'],
    (list) => {
      if (Array.isArray(list) && list.length > 1 && draggingIndex.value === -1 && !sortMode.value) {
        sortListBySavedOrder()
      }
    },
    {immediate: true}
)

const toggleSortMode = () => {
  if (sortMode.value) {
    endDrag()
    syncSortOrder()
    sortMode.value = false
    return
  }
  if (totalCount.value < 2) {
    return
  }
  sortListBySavedOrder()
  syncSortOrder()
  sortMode.value = true
}

const onCardClick = item => {
  if (sortMode.value) {
    return
  }
  notificationConfigRef.value?.show(item)
}

const moveItem = (fromIndex, toIndex) => {
  const list = props.config['notificationConfigList']
  if (!Array.isArray(list)) {
    return
  }
  if (fromIndex < 0 || toIndex < 0 || fromIndex >= list.length || toIndex >= list.length || fromIndex === toIndex) {
    return
  }
  const [moved] = list.splice(fromIndex, 1)
  list.splice(toIndex, 0, moved)
  syncSortOrder()
}

const findDropTargetIndex = (clientX, clientY) => {
  const container = gridRef.value?.$el || gridRef.value
  if (!container) {
    return -1
  }
  const cards = container.querySelectorAll('.notification-card')
  for (const el of cards) {
    const rect = el.getBoundingClientRect()
    if (
        clientX >= rect.left &&
        clientX <= rect.right &&
        clientY >= rect.top &&
        clientY <= rect.bottom
    ) {
      const idx = Number(el.dataset.sortIdx)
      if (!Number.isNaN(idx)) {
        return idx
      }
    }
  }
  return -1
}

const handlePointerMove = e => {
  if (activePointerId !== e.pointerId || draggingIndex.value === -1 || !dragPreview.value) {
    return
  }
  e.preventDefault()
  const x = e.clientX - pointerOffsetX
  const y = e.clientY - pointerOffsetY
  // shallowRef 就地更新坐标不触发重渲染，同时保证交换重排时不会闪回旧位置
  dragPreview.value.x = x
  dragPreview.value.y = y
  // 直接更新悬浮层 transform，绕过 Vue 响应式实现零延迟跟手
  if (dragPreviewRef.value) {
    dragPreviewRef.value.style.transform = `translate3d(${x}px, ${y}px, 0) scale(1.02)`
  }

  // 接近视口顶部或底部边缘时轻度自动滚动，便于移动端长列表拖动
  const edgeThreshold = 64
  if (e.clientY < edgeThreshold) {
    window.scrollBy(0, -10)
  } else if (e.clientY > window.innerHeight - edgeThreshold) {
    window.scrollBy(0, 10)
  }

  // 交换冷却窗口，避免 TransitionGroup 位移动画期间反复触发来回抖动
  const now = performance.now()
  if (now - lastSwapTime < 140) {
    return
  }

  const targetIdx = findDropTargetIndex(e.clientX, e.clientY)
  if (targetIdx !== -1 && targetIdx !== draggingIndex.value) {
    moveItem(draggingIndex.value, targetIdx)
    draggingIndex.value = targetIdx
    lastSwapTime = now
  }
}

const endDrag = () => {
  if (activeCaptureEl && activePointerId !== null) {
    try {
      activeCaptureEl.releasePointerCapture(activePointerId)
    } catch (_) {
    }
  }
  activePointerId = null
  activeCaptureEl = null
  draggingIndex.value = -1
  dragPreview.value = null
  window.removeEventListener('pointermove', handlePointerMove)
  window.removeEventListener('pointerup', endDrag)
  window.removeEventListener('pointercancel', endDrag)
}

const onPointerDown = (e, idx) => {
  if (!sortMode.value) {
    return
  }
  if (e.pointerType === 'mouse' && e.button !== 0) {
    return
  }
  const list = props.config['notificationConfigList'] || []
  const item = list[idx]
  if (!item) {
    return
  }
  e.preventDefault()
  const cardEl = e.currentTarget
  const rect = cardEl.getBoundingClientRect()
  activePointerId = e.pointerId
  activeCaptureEl = cardEl
  pointerOffsetX = e.clientX - rect.left
  pointerOffsetY = e.clientY - rect.top
  draggingIndex.value = idx
  dragPreview.value = {
    item,
    x: rect.left,
    y: rect.top,
    width: rect.width,
    height: rect.height
  }
  try {
    cardEl.setPointerCapture(e.pointerId)
  } catch (_) {
  }
  window.addEventListener('pointermove', handlePointerMove, {passive: false})
  window.addEventListener('pointerup', endDrag)
  window.addEventListener('pointercancel', endDrag)
}

onBeforeUnmount(() => {
  endDrag()
})

const resolveCardLabel = item => {
  if (item?.notificationType === 'PLUGIN') {
    const key = item.pluginName || ''
    return notificationPluginMap.value[key] || key || '插件通知'
  }
  return getLabel(item?.notificationType)
}

onMounted(() => {
  notificationPlugins()
      .then(res => {
        if (Array.isArray(res.data)) {
          const map = {}
          for (const p of res.data) {
            if (p?.id) {
              map[p.id] = p.name || p.id
            }
          }
          notificationPluginMap.value = map
        }
      })
      .catch(() => {})
})

const totalCount = computed(() => (props.config['notificationConfigList'] || []).length)
const enabledCount = computed(() => (props.config['notificationConfigList'] || []).filter(item => item['enable']).length)

const add = () => {
  addLoading.value = true
  newNotification()
      .then((res) => {
        props.config['notificationConfigList'].push(res.data)
        syncSortOrder()
        notificationConfigRef.value?.show(res.data)
      })
      .finally(() => {
        addLoading.value = false
      })
}

// 与编辑弹窗共用配置状态，切换后沿用设置页的保存流程。
const toggleNotification = (notification) => {
  notification.enable = !notification.enable
}

const del = (it) => {
  props.config['notificationConfigList'] = props.config['notificationConfigList'].filter(item => item !== it)
  syncSortOrder()
}
</script>

<style scoped>
.notification-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.notification-block {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.notification-template-block {
  padding: 6px 18px;
}

.notification-block-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--app-border);
}

.notification-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.notification-block-heading h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.notification-count {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.notification-block-heading p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.notification-block-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.notification-empty {
  padding: 28px 12px;
  text-align: center;
}

.notification-empty-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.notification-empty-desc {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.notification-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 10px;
}

.notification-card {
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 10px;
  padding: 13px 14px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  cursor: pointer;
  transition: transform 0.18s ease, border-color 0.18s ease, background-color 0.18s ease;
}

.notification-card:hover {
  transform: translateY(-2px);
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.notification-card.is-enabled {
  border-color: rgba(52, 211, 153, 0.22);
}

.notification-card.is-sort-mode {
  cursor: grab;
  touch-action: none;
  user-select: none;
  -webkit-user-select: none;
  border-style: dashed;
  border-color: color-mix(in srgb, var(--el-color-primary) 42%, var(--app-border));
}

.notification-card.is-sort-mode:active {
  cursor: grabbing;
}

.notification-card.is-sort-mode:hover {
  transform: none;
}

.notification-card.is-drag-placeholder {
  opacity: 0.28;
  border-style: dashed;
  border-color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 6%, transparent);
}

.notification-drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.notification-sort-controls {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}

.notification-sort-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 19px;
  padding: 0 5px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
}

.notification-sort-move {
  transition: transform 0.2s ease;
}

.notification-grid.is-dragging .notification-card {
  transition: transform 0.2s ease, opacity 0.15s ease;
}

.notification-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.notification-card-heading {
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
}

.notification-status {
  flex: 0 0 8px;
  width: 8px;
  height: 8px;
  box-sizing: border-box;
  border: 1.5px solid var(--el-text-color-placeholder);
  border-radius: 50%;
}

.notification-status.is-enabled {
  border-color: #34d399;
  background: #34d399;
  box-shadow: 0 0 8px rgba(52, 211, 153, 0.75);
}

.notification-card-title {
  min-width: 0;
  margin: 0;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.4;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notification-card.is-disabled .notification-card-title {
  color: var(--el-text-color-secondary);
}

.notification-more-button {
  color: var(--el-text-color-secondary);
}

.notification-card-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.notification-card-text {
  min-width: 0;
  flex: 1;
  color: var(--el-text-color-secondary);
}

.notification-state-badge {
  flex-shrink: 0;
  height: 19px;
  padding: 0 7px;
  display: inline-flex;
  align-items: center;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.notification-state-badge.is-enabled {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.template-collapse-title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  font-size: 14px;
  font-weight: 650;
}

.template-collapse-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--el-text-color-secondary);
}

.template-textarea :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
}

.notification-template-link {
  width: 100%;
  margin-top: 8px;
  justify-content: end;
}

@media (max-width: 700px) {
  .notification-block-heading {
    flex-direction: column;
    align-items: stretch;
  }

  .notification-block-actions {
    justify-content: flex-end;
  }
}
</style>

<style>
/* 拖动中的悬浮卡片（Teleport 到 body，需全局样式） */
.notification-drag-preview {
  position: fixed;
  top: 0;
  left: 0;
  z-index: 9999;
  pointer-events: none;
  margin: 0;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 10px;
  padding: 13px 14px;
  border-radius: 11px;
  border: 1.5px solid var(--el-color-primary);
  background: var(--app-surface-strong, var(--el-bg-color-overlay));
  box-shadow: 0 14px 32px rgba(0, 0, 0, 0.22), 0 0 0 1px color-mix(in srgb, var(--el-color-primary) 24%, transparent);
  opacity: 0.96;
  transition: none !important;
  will-change: transform;
  user-select: none;
  -webkit-user-select: none;
}

.notification-drag-preview .notification-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.notification-drag-preview .notification-card-heading {
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
}

.notification-drag-preview .notification-drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--el-color-primary);
  flex-shrink: 0;
}

.notification-drag-preview .notification-card-title {
  min-width: 0;
  margin: 0;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.4;
  font-weight: 600;
  color: var(--el-text-color-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notification-drag-preview .notification-card-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.notification-drag-preview .notification-preview-text {
  min-width: 0;
  flex: 1;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notification-drag-preview .notification-sort-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 19px;
  padding: 0 5px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
}

.notification-drag-preview .notification-state-badge {
  flex-shrink: 0;
  height: 19px;
  padding: 0 7px;
  display: inline-flex;
  align-items: center;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.notification-drag-preview .notification-state-badge.is-enabled {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

/* 通知组件通用样式 - 非scoped以便子组件使用 */
.notification-input-width {
  width: 160px !important;
}

.notification-flex-between {
  justify-content: space-between;
  width: 100%;
}

.notification-margin-top-right {
  margin-top: 4px;
  margin-right: 4px;
}

.notification-margin-top-center {
  margin-top: 4px;
  align-items: center;
}

.notification-margin-left {
  margin-left: 4px;
}

.notification-flex-end {
  display: flex;
  justify-content: end;
}
</style>
