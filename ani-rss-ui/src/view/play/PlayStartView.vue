<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      width="min(880px, calc(100vw - 24px))"
      :title="playItem.name"
      @close="onClose">
    <div
        class="play-dialog-body"
        v-loading="loading"
        element-loading-text="正在加载播放器…">
      <component :is="playerComponent"
                 :playItem="playItem"
                 v-if="dialogVisible && playerComponent"/>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref, shallowRef} from "vue";
import {toApiFile} from "@/js/global.js";
import {ElMessage} from "element-plus";

const loading = ref(false)
const dialogVisible = ref(false)
const playItem = ref({})

// 缓存已加载的组件，避免 Vue 对组件定义进行深层响应式代理。
const playerComponent = shallowRef()

const show = async (pi) => {
  playItem.value = {...pi}
  playItem.value.src = playItem.value.streamUrl || toApiFile(playItem.value.filename)
  loading.value = true
  dialogVisible.value = true

  try {
    if (playerComponent.value) {
      return
    }

    const {default: component} = await import("./MoviPlayerView.vue")
    playerComponent.value = component
  } catch {
    ElMessage.error('播放器加载失败，请刷新页面后重试')
    dialogVisible.value = false
  } finally {
    loading.value = false
  }
}

defineExpose({
  show
})

const onClose = () => {
  dialogVisible.value = false
  playItem.value = {}
}
</script>

<style scoped>
.play-dialog-body {
  width: 100%;
  min-height: 260px;
}
</style>
