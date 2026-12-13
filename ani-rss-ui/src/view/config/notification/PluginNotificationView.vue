<template>
  <template v-if="notificationConfig['notificationType'] === 'PLUGIN'">
    <el-form label-width="auto" class="plugin-notify-form">
      <el-form-item v-if="showTemplate" label="通知模版">
        <el-input
            v-model="notificationConfig['notificationTemplate']"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 6 }"
            placeholder="${notification}"/>
      </el-form-item>
      <template v-if="fields.length > 0">
        <el-form-item
            v-for="field in fields"
            :key="field.key"
            :label="field.label || field.key"
            :required="Boolean(field.required)">
          <el-switch
              v-if="field.type === 'switch'"
              v-model="pluginParams[field.key]"/>
          <el-input-number
              v-else-if="field.type === 'number'"
              v-model="pluginParams[field.key]"
              :min="field.min"
              :max="field.max"
              class="full-width"/>
          <el-select
              v-else-if="field.type === 'select'"
              v-model="pluginParams[field.key]"
              :placeholder="field.placeholder || '请选择'"
              class="full-width">
            <el-option
                v-for="opt in normalizeOptions(field.options)"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"/>
          </el-select>
          <el-input
              v-else-if="field.type === 'textarea'"
              v-model="pluginParams[field.key]"
              type="textarea"
              :autosize="{ minRows: 2, maxRows: 6 }"
              :placeholder="field.placeholder || ''"/>
          <el-input
              v-else-if="field.type === 'password'"
              v-model.trim="pluginParams[field.key]"
              show-password
              autocomplete="new-password"
              :placeholder="field.placeholder || ''"/>
          <el-input
              v-else
              v-model.trim="pluginParams[field.key]"
              :placeholder="field.placeholder || ''"/>
          <div v-if="field.desc" class="plugin-field-desc">{{ field.desc }}</div>
        </el-form-item>
      </template>
      <el-alert
          v-else-if="!showTemplate"
          type="info"
          show-icon
          :closable="false"
          title="该通知插件未声明额外表单参数，可直接保存并测试通知"/>
    </el-form>
  </template>
</template>

<script setup>
import {computed, watch} from "vue";

const props = defineProps(['notificationConfig', 'plugin'])

const fields = computed(() => {
  const list = props.plugin?.params?.fields
  return Array.isArray(list) ? list : []
})

// 默认支持独立通知模板，仅在插件显式声明 params.template = false（如纯动作类插件）时隐藏
const showTemplate = computed(() => props.plugin?.params?.template !== false)

// 确保 notificationConfig.pluginParams 始终为对象，避免未初始化导致绑定异常
const pluginParams = computed(() => {
  if (!props.notificationConfig.pluginParams || typeof props.notificationConfig.pluginParams !== 'object') {
    props.notificationConfig.pluginParams = {}
  }
  return props.notificationConfig.pluginParams
})

const normalizeOptions = options => {
  if (!Array.isArray(options)) {
    return []
  }
  return options.map(opt => {
    if (typeof opt === 'object' && opt !== null) {
      return {label: opt.label ?? String(opt.value ?? ''), value: opt.value}
    }
    return {label: String(opt), value: opt}
  })
}

// 切换插件时自动填充尚未设置的字段默认值
watch(
    () => [props.notificationConfig?.notificationType, props.notificationConfig?.pluginName, fields.value],
    () => {
      if (props.notificationConfig?.notificationType !== 'PLUGIN') {
        return
      }
      const params = pluginParams.value
      for (const field of fields.value) {
        if (field.key && params[field.key] === undefined && field.default !== undefined) {
          params[field.key] = field.default
        }
      }
    },
    {immediate: true}
)
</script>

<style scoped>
.plugin-notify-form {
  width: 100%;
}

.plugin-field-desc {
  width: 100%;
  margin-top: 4px;
  font-size: 11px;
  line-height: 1.45;
  color: var(--el-text-color-secondary);
}
</style>
