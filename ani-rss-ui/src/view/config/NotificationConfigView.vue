<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="修改通知"
      width="min(680px, calc(100vw - 24px))">
    <el-scrollbar max-height="min(68vh, 560px)" class="notification-config-scrollbar">
      <div class="notify-dialog-body">
        <section class="notify-block">
          <div class="notify-block-header">
            <div>
              <div class="notify-block-title no-margin">基础信息</div>
              <div class="notify-block-desc">选择通知渠道、备注名称及触发时机</div>
            </div>
            <div class="notify-enable-pill" :class="{ 'is-enabled': notificationConfig['enable'] }">
              <span>{{ notificationConfig['enable'] ? '已启用' : '已禁用' }}</span>
              <el-switch v-model="notificationConfig['enable']" size="small"/>
            </div>
          </div>

          <div class="notify-grid-2 mt-12">
            <div class="notify-field">
              <label class="notify-field-label">通知类型</label>
              <el-select v-model="selectedChannel" class="full-width">
                <el-option v-for="it in channelOptions"
                           :key="it.value"
                           :label="it.label"
                           :value="it.value"/>
              </el-select>
            </div>

            <div class="notify-field">
              <label class="notify-field-label">备注</label>
              <el-input v-model="notificationConfig['comment']" placeholder="无备注" class="full-width"/>
            </div>
          </div>

          <div class="notify-field mt-12">
            <label class="notify-field-label">触发状态</label>
            <el-checkbox-group v-model:model-value="notificationConfig['statusList']" class="status-chip-group">
              <label
                  v-for="item in statusOptions"
                  :key="item.value"
                  class="status-chip"
                  :class="{ 'is-checked': isStatusChecked(item.value) }">
                <el-checkbox :label="item.label" :value="item.value"/>
              </label>
            </el-checkbox-group>
          </div>
        </section>

        <section class="notify-block notify-channel-block">
          <div class="notify-block-header">
            <div class="notify-block-title no-margin">{{ currentTypeLabel }} · 渠道参数</div>
          </div>
          <div class="notify-channel-fields mt-12">
            <EmbyRefreshNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <MailNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <ServerChanNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <BarkNotificationView v-model:config="props.config" v-model:notification-config="notificationConfig"/>
            <TelegramNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <WebhookNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <AstrBotNotificationView v-model:notification-config="notificationConfig"/>
            <ShellNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <FileMoveNotificationView v-model:notification-config="notificationConfig" v-model:config="props.config"/>
            <OpenListUploadNotificationView v-model:config="props.config" v-model:notification-config="notificationConfig"/>
            <PluginNotificationView :notification-config="notificationConfig" :plugin="currentPlugin"/>
          </div>
        </section>

        <section class="notify-block">
          <div class="notify-block-title">执行策略</div>
          <div class="notify-grid-2">
            <div class="notify-field">
              <label class="notify-field-label">执行顺序</label>
              <el-input-number v-model="notificationConfig['sort']" class="full-width"/>
            </div>

            <div class="notify-field">
              <label class="notify-field-label">失败重试次数</label>
              <el-input-number :min="0" :max="100" v-model="notificationConfig['retry']" class="full-width"/>
            </div>
          </div>
        </section>
      </div>
    </el-scrollbar>

    <template #footer>
      <div class="notification-config-footer">
        <el-button bg text @click="messageTest" icon="Odometer" :loading="messageTestLoading">
          测试通知
        </el-button>
        <el-button @click="dialogVisible = false" icon="Check" type="primary">
          确定
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, onMounted, ref} from "vue";
import EmbyRefreshNotificationView from "./notification/EmbyRefreshNotificationView.vue";
import MailNotificationView from "./notification/MailNotificationView.vue";
import ServerChanNotificationView from "./notification/ServerChanNotificationView.vue";
import TelegramNotificationView from "./notification/TelegramNotificationView.vue";
import WebhookNotificationView from "./notification/WebhookNotificationView.vue";
import ShellNotificationView from "./notification/ShellNotificationView.vue";
import {notificationTypeList} from "@/js/notification-type.js";
import {ElMessage} from "element-plus";
import FileMoveNotificationView from "./notification/FileMoveNotificationView.vue";
import OpenListUploadNotificationView from "./notification/OpenListUploadNotificationView.vue";
import {notificationPlugins as fetchNotificationPlugins, testNotification} from "@/js/http.js";
import BarkNotificationView from "./notification/BarkNotificationView.vue";
import AstrBotNotificationView from "./notification/AstrBotNotificationView.vue";
import PluginNotificationView from "./notification/PluginNotificationView.vue";

const statusOptions = [
  {label: '开始下载', value: 'DOWNLOAD_START'},
  {label: '下载完成', value: 'DOWNLOAD_END'},
  {label: '缺集', value: 'OMIT'},
  {label: '错误', value: 'ERROR'},
  {label: '订阅完结', value: 'COMPLETED'},
  {label: '摸鱼检测', value: 'PROCRASTINATING'}
]

let notificationConfig = ref({
  "comment": "无备注",
  "notificationTemplate": "${notification}",
  "notificationType": "TELEGRAM",
  "mailSMTPHost": "smtp.qq.com",
  "mailSMTPPort": 465,
  "mailFrom": "",
  "mailPassword": "",
  "mailSSLEnable": true,
  "mailTLSEnable": false,
  "mailAddressee": "",
  "mailImage": true,
  "serverChanType": "SERVER_CHAN",
  "serverChanSendKey": "",
  "serverChan3ApiUrl": "",
  "serverChanTitleAction": true,
  "telegramBotToken": "",
  "telegramChatId": "",
  "telegramTopicId": -1,
  "telegramApiHost": "https://api.telegram.org",
  "telegramImage": true,
  "telegramFormat": "",
  "webHookMethod": "POST",
  "webHookUrl": "",
  "webHookBody": "",
  // 与后端默认配置保持一致，切换通知类型时可直接填写 AstrBot 配置。
  "astrBotHost": "http://127.0.0.1:6185",
  "astrBotApiKey": "",
  "astrBotUmo": "",
  "astrBotImage": true,
  "embyRefresh": false,
  "embyApiKey": "",
  "embyRefreshViewIds": [],
  "embyDelayed": 0,
  "statusList": [
    "DOWNLOAD_START",
    "OMIT",
    "ERROR"
  ]
})

const pluginList = ref([])

const channelOptions = computed(() => {
  const builtIn = notificationTypeList.map(it => ({
    label: it.label,
    value: it.name
  }))
  const plugins = pluginList.value.map(p => ({
    label: `${p.name || p.id}（插件）`,
    value: `PLUGIN:${p.id}`
  }))
  return [...builtIn, ...plugins]
})

const currentPlugin = computed(() => {
  if (notificationConfig.value['notificationType'] !== 'PLUGIN') {
    return null
  }
  return pluginList.value.find(p => p.id === notificationConfig.value['pluginName']) || null
})

// 统一映射内置渠道与插件渠道（PLUGIN:<pluginId>）
const selectedChannel = computed({
  get: () => {
    if (notificationConfig.value['notificationType'] === 'PLUGIN') {
      return `PLUGIN:${notificationConfig.value['pluginName'] || ''}`
    }
    return notificationConfig.value['notificationType']
  },
  set: value => {
    if (typeof value === 'string' && value.startsWith('PLUGIN:')) {
      const pluginId = value.slice(7)
      notificationConfig.value['notificationType'] = 'PLUGIN'
      notificationConfig.value['pluginName'] = pluginId
      if (!notificationConfig.value['pluginParams'] || typeof notificationConfig.value['pluginParams'] !== 'object') {
        notificationConfig.value['pluginParams'] = {}
      }
      return
    }
    notificationConfig.value['notificationType'] = value
    notificationConfig.value['pluginName'] = ''
  }
})

const currentTypeLabel = computed(() => {
  if (notificationConfig.value['notificationType'] === 'PLUGIN') {
    return currentPlugin.value?.name || notificationConfig.value['pluginName'] || '插件通知'
  }
  const found = notificationTypeList.find(it => it.name === notificationConfig.value['notificationType'])
  return found ? found.label : (notificationConfig.value['notificationType'] || '通知')
})

onMounted(() => {
  fetchNotificationPlugins()
      .then(res => {
        if (Array.isArray(res.data)) {
          pluginList.value = res.data
        }
      })
      .catch(() => {})
})

const isStatusChecked = (value) => {
  return Array.isArray(notificationConfig.value['statusList'])
      && notificationConfig.value['statusList'].includes(value)
}

const messageTestLoading = ref(false)

const messageTest = () => {
  messageTestLoading.value = true

  let config = JSON.parse(JSON.stringify(notificationConfig.value))
  config.embyDelayed = 0

  testNotification(config)
      .then(res => {
        ElMessage.success(res.message)
      })
      .finally(() => {
        messageTestLoading.value = false
      })
}

let dialogVisible = ref(false)

let props = defineProps(['config'])

let show = (newNotificationConfig) => {
  notificationConfig.value = newNotificationConfig
  dialogVisible.value = true
}

defineExpose({
  show
})
</script>

<style scoped>
.notification-config-scrollbar {
  padding-right: 6px;
}

.notify-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 2px 4px 6px;
}

.notify-block {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.notify-block-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.notify-block-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.notify-block-title.no-margin {
  margin-bottom: 2px;
}

.notify-block-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.notify-enable-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.notify-enable-pill.is-enabled {
  color: var(--el-color-primary);
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.notify-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.notify-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.notify-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.status-chip-group {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.status-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 11px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.status-chip :deep(.el-checkbox) {
  height: 26px;
  margin-right: 0;
}

.status-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.notify-channel-fields :deep(.settings-item) {
  margin-bottom: 12px;
}

.notify-channel-fields :deep(.settings-item:last-child) {
  margin-bottom: 0;
}

.notify-channel-fields :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.55;
}

.notification-config-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.mt-12 {
  margin-top: 12px;
}

@media (max-width: 640px) {
  .notify-grid-2 {
    grid-template-columns: 1fr;
  }
}
</style>
