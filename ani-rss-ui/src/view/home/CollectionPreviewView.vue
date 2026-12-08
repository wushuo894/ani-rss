<template>
  <el-dialog
      v-model="dialogVisible"
      append-to-body
      align-center
      center
      title="合集预览"
      width="min(980px, calc(100vw - 24px))">
    <div class="preview-shell">
      <div class="preview-toolbar">
        <el-input
            v-model.trim="keyword"
            class="preview-search"
            placeholder="按原标题或重命名结果筛选"
            prefix-icon="Search"
            clearable/>
        <span class="preview-count-pill">
          共 {{ filteredList.length }}<template v-if="keyword"> / {{ list.length }}</template> 项
        </span>
      </div>

      <div v-if="subgroup && subgroup !== props.data.ani.subgroup" class="subgroup-banner">
        <div class="subgroup-banner-copy">
          <span class="subgroup-badge">自动识别</span>
          <span>检测到字幕组为 <strong>{{ subgroup }}</strong>，是否应用并重新生成预览？</span>
        </div>
        <el-button type="primary" size="small" plain @click="closeAlert">
          应用字幕组
        </el-button>
      </div>

      <div class="preview-table-wrap">
        <div v-if="loading" class="preview-skeleton">
          <div v-for="idx in 7" :key="idx" class="skeleton-row">
            <span class="sk sk-title"/>
            <span class="sk sk-rename"/>
            <span class="sk sk-ep"/>
            <span class="sk sk-size"/>
          </div>
        </div>

        <el-table
            v-else
            :data="filteredList"
            height="460"
            size="small"
            scrollbar-always-on
            stripe>
          <el-table-column label="原标题" min-width="340" prop="title" show-overflow-tooltip/>
          <el-table-column label="重命名预览" min-width="280" prop="reName" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="mono-cell">{{ row.reName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="集数" width="84" align="center">
            <template #default="{ row }">
              <span class="ep-pill">{{ row.episode }}</span>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="106" align="right">
            <template #default="{ row }">
              <span class="size-cell">{{ row.formatSize }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <template #footer>
      <div class="preview-footer">
        <span class="preview-footer-hint">确认重命名与集数识别无误后，返回上一页点击「开始下载」</span>
        <el-button bg icon="Close" text @click="dialogVisible = false">关闭</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref} from "vue";
import * as http from "@/js/http.js";

let dialogVisible = ref(false)
let loading = ref(false)
let keyword = ref('')
let list = ref([])
let subgroup = ref('')

const filteredList = computed(() => {
  const q = keyword.value.toLowerCase()
  if (!q) {
    return list.value
  }
  return list.value.filter(item =>
      String(item.title || '').toLowerCase().includes(q)
      || String(item.reName || '').toLowerCase().includes(q)
  )
})

let show = () => {
  subgroup.value = ''
  keyword.value = ''
  dialogVisible.value = true
  loading.value = true
  http.previewCollection(props.data)
      .then(res => {
        list.value = res.data || []
        subgroup.value = getSubgroup()
      })
      .finally(() => {
        loading.value = false
      })
}

let getSubgroup = () => {
  if (!list.value) {
    return ''
  }

  let subgroups = list.value
      .map(item => item['title'])
      .map(item => item.match(/^\[(.+?)]/))
      .filter(item => item)
      .map(item => item[1])

  if (subgroups) {
    return subgroups[0]
  }

  return ''
}

let closeAlert = () => {
  props.data.ani.subgroup = subgroup.value
  show()
}

defineExpose({show})

let props = defineProps(['data'])
</script>

<style scoped>
.preview-shell {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.preview-search {
  max-width: 340px;
}

.preview-count-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.subgroup-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 9%, transparent);
  font-size: 12px;
  color: var(--el-text-color-primary);
}

.subgroup-banner-copy {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.subgroup-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 650;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 16%, transparent);
}

.preview-table-wrap {
  border-radius: 12px;
  border: 1px solid var(--app-border);
  overflow: hidden;
  background: var(--app-surface);
}

.preview-skeleton {
  height: 460px;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.skeleton-row {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1.1fr) 56px 76px;
  gap: 14px;
  align-items: center;
  padding: 12px 10px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
}

.sk {
  height: 14px;
  border-radius: 6px;
  background: linear-gradient(
      90deg,
      var(--el-fill-color) 25%,
      var(--el-fill-color-light) 50%,
      var(--el-fill-color) 75%
  );
  background-size: 220% 100%;
  animation: preview-shimmer 1.4s ease-in-out infinite;
}

@keyframes preview-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

.mono-cell {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.ep-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 30px;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
}

.size-cell {
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
}

.preview-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--app-border);
}

.preview-footer-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
