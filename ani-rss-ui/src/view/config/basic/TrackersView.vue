<template>
  <div class="basic-panel">
    <section class="basic-block">
      <div class="block-header-row">
        <div>
          <div class="basic-block-title no-margin">Tracker 更新地址</div>
          <div class="basic-desc">每行输入一个 Tracker 列表订阅链接（该功能暂不支持 Transmission）</div>
        </div>
      </div>

      <div class="mt-12">
        <el-input v-model:model-value="props.config.trackersUpdateUrls"
                  :autosize="{ minRows: 3, maxRows: 8 }"
                  placeholder="换行输入多个 Tracker 订阅地址"
                  class="full-width mono-textarea"
                  type="textarea"/>
      </div>

      <div class="tracker-footer mt-12">
        <label class="option-chip" :class="{ 'is-checked': props.config.autoTrackersUpdate }">
          <el-checkbox v-model:model-value="props.config.autoTrackersUpdate" label="每天 1:00 自动更新"/>
        </label>
        <el-button :loading="trackersUpdateLoading" bg type="primary" icon="Refresh" @click="trackersUpdate">
          立即更新
        </el-button>
      </div>
    </section>
  </div>
</template>

<script setup>
import {ElMessage} from "element-plus";
import {ref} from "vue";
import * as http from "@/js/http.js";

let trackersUpdateLoading = ref(false)

let trackersUpdate = () => {
  trackersUpdateLoading.value = true
  http.trackersUpdate(props.config)
      .then(res => {
        ElMessage.success(res.message);
      })
      .finally(() => {
        trackersUpdateLoading.value = false
      })
}

let props = defineProps(['config'])
</script>

<style scoped>
.basic-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.basic-block {
  padding: 14px 16px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.block-header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.basic-block-title.no-margin {
  margin-bottom: 2px;
  font-size: 13px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.basic-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
  line-height: 1.45;
}

.mono-textarea :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
}

.tracker-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

.option-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.option-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.mt-12 {
  margin-top: 12px;
}
</style>
