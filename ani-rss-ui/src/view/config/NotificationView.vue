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
          <p>点击任意卡片即可编辑推送参数，支持同时启用多个通知渠道</p>
        </div>
        <el-button
            icon="Plus"
            type="primary"
            size="small"
            @click="add"
            :loading="addLoading">
          添加通知
        </el-button>
      </div>

      <div v-if="!totalCount" class="notification-empty">
        <div class="notification-empty-title">暂无通知渠道</div>
        <div class="notification-empty-desc">点击右上角「添加通知」配置 Telegram、邮箱、Emby 刷新等渠道</div>
      </div>

      <div v-else class="notification-grid">
        <div
            v-for="(it, idx) in props.config['notificationConfigList']"
            :key="idx"
            class="notification-card"
            :class="{ 'is-enabled': it['enable'], 'is-disabled': !it['enable'] }"
            role="button"
            tabindex="0"
            @click="notificationConfigRef?.show(it)"
            @keydown.enter="notificationConfigRef?.show(it)">
          <div class="notification-card-top">
            <div class="notification-card-heading">
              <el-tooltip :content="it['enable'] ? '已启用' : '已禁用'" placement="top">
                <span
                    class="notification-status"
                    :class="{ 'is-enabled': it['enable'] }"
                    role="img"
                    :aria-label="it['enable'] ? '已启用' : '已禁用'"/>
              </el-tooltip>
              <el-tooltip :content="resolveCardLabel(it)" placement="top">
                <p class="notification-card-title">
                  {{ resolveCardLabel(it) }}
                </p>
              </el-tooltip>
            </div>
            <div @click.stop>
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
      </div>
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
import {computed, onMounted, ref} from "vue";

import {getLabel} from "@/js/notification-type.js";
import {Delete, Edit, SwitchButton} from "@element-plus/icons-vue";
import {newNotification, notificationPlugins} from "@/js/http.js";

const addLoading = ref(false)
const notificationConfigRef = ref()
const notificationPluginMap = ref({})
const props = defineProps(['config'])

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
}
</style>

<style>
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
