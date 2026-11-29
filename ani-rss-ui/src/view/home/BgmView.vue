<template>
  <el-dialog
      v-model="dialogVisible"
      center class="bgm-dialog" title="选择 Bangumi 条目" width="860px">
    <div class="bgm-dialog-content">
      <div class="bgm-search-container">
        <el-input v-model="name" class="bgm-search-input" @keyup.enter="search"
                  placeholder="输入动画名称搜索" clearable>
          <template #prefix>
            <el-icon>
              <Search/>
            </el-icon>
          </template>
        </el-input>
        <el-button type="primary" :loading="searchLoading" :disabled="!name.trim()" @click="search">
          搜索
        </el-button>
      </div>
      <div v-if="!list.length && !searchLoading" class="bgm-empty">
        <el-icon>
          <Search/>
        </el-icon>
        <span>{{ name ? '没有找到匹配的条目' : '输入名称开始搜索' }}</span>
      </div>
      <el-table v-else size="default" :data="list" height="500px" class="bgm-table" stripe>
        <el-table-column prop="id" label="ID" width="82"/>
        <el-table-column label="封面" width="92">
          <template #default="it">
            <img class="bgm-cover" :alt="it.row.name" :src="proxyImage(it.row.images?.large)" loading="lazy">
          </template>
        </el-table-column>
        <el-table-column label="名称" min-width="240">
          <template #default="it">
            <div class="bgm-name">
              <strong>{{ it.row.nameCn || it.row.name }}</strong>
              <span v-if="it.row.nameCn && it.row.name !== it.row.nameCn">{{ it.row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="链接" prop="url" min-width="200" show-overflow-tooltip/>
        <el-table-column label="" width="92" fixed="right">
          <template #default="it">
            <el-button type="primary" link @click="ok(it.row)">选择</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </el-dialog>
</template>
<script setup>
import {ref} from "vue";
import {Search} from "@element-plus/icons-vue";
import {proxyImage} from "@/js/global.js";
import * as http from "@/js/http.js";

let dialogVisible = ref(false)

let name = ref('')

let searchLoading = ref(false)
let list = ref([])

let search = () => {
  searchLoading.value = true
  http.searchBgm(name.value)
      .then(res => {
        list.value = res.data
      })
      .finally(() => {
        searchLoading.value = false
      })
}

let show = (s) => {
  name.value = ''
  if (s) {
    name.value = s
    search()
  }
  list.value = []
  dialogVisible.value = true
}

let ok = (it) => {
  emit('callback', it)
  dialogVisible.value = false
}

defineExpose({show})

const emit = defineEmits(['callback'])
</script>

<style scoped>
.bgm-dialog-content {
  min-height: 320px;
}

.bgm-search-container {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  margin-bottom: 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: var(--el-border-radius-base);
  background: var(--el-fill-color-light);
}

.bgm-search-input {
  flex: 1;
}

.bgm-table {
  overflow: hidden;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: var(--el-border-radius-base);
}

.bgm-cover {
  display: block;
  width: 52px;
  height: 72px;
  object-fit: cover;
  border-radius: 6px;
  background: var(--el-fill-color-light);
}

.bgm-name {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.bgm-name strong {
  overflow: hidden;
  color: var(--el-text-color-primary);
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bgm-name span {
  overflow: hidden;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bgm-empty {
  display: flex;
  min-height: 280px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--el-text-color-secondary);
  font-size: 14px;
}

.bgm-empty .el-icon {
  color: var(--el-color-primary-light-3);
  font-size: 42px;
}

@media (max-width: 700px) {
  :deep(.bgm-dialog) {
    width: calc(100% - 24px) !important;
  }

  .bgm-search-container {
    padding: 8px;
  }

  .bgm-table :deep(.el-table__cell) {
    padding: 8px 4px;
  }
}
</style>
