<template>
  <div class="subscription-page app-page-layout">
    <AddView ref="addRef"/>
    <CollectionView ref="collectionRef"/>
    <ManageView ref="manageRef"/>
    <PageHeaderView title="订阅" :subtitle="`共 ${subscriptionTotal} 个订阅`"/>
    <div class="subscription-body app-page-content app-page-padding">
      <div class="subscription-toolbar">
        <div class="subscription-filters">
          <el-input
              v-model="title"
              class="subscription-search"
              clearable
              placeholder="搜索番剧标题或拼音…"
              prefix-icon="Search"
              @clear="changeFilterList"
              @input="changeFilterList"/>
          <el-select
              v-model:model-value="releaseDate"
              class="subscription-select"
              clearable
              placeholder="全部日期"
              @change="selectChange">
            <el-option v-for="it in releaseDateList"
                       :key="it"
                       :label="it"
                       :value="it"/>
          </el-select>
          <div class="subscription-status-pills" role="tablist" aria-label="订阅状态筛选">
            <button
                v-for="selectItem in enableSelect"
                :key="selectItem.label"
                type="button"
                class="status-pill-btn"
                :class="{ 'is-active': enable === selectItem.label }"
                @click="selectEnable(selectItem.label)">
              {{ selectItem.label }}
            </button>
          </div>
        </div>
        <div class="subscription-actions">
          <el-dropdown
              split-button
              type="primary"
              trigger="click"
              placement="bottom-end"
              class="add-split-dropdown"
              @click="addRef?.show">
            <span class="add-split-label">
              <el-icon><Plus/></el-icon>
              <span class="add-split-text">添加</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu class="add-dropdown-menu">
                <el-dropdown-item @click="addRef?.show">
                  <div class="add-menu-item">
                    <span class="add-menu-icon is-primary">
                      <el-icon><DocumentAdd/></el-icon>
                    </span>
                    <div class="add-menu-copy">
                      <div class="add-menu-title">添加订阅</div>
                      <div class="add-menu-desc">订阅连载番剧 RSS 自动追更</div>
                    </div>
                  </div>
                </el-dropdown-item>
                <el-dropdown-item @click="collectionRef?.show">
                  <div class="add-menu-item">
                    <span class="add-menu-icon is-accent">
                      <el-icon><FolderAdd/></el-icon>
                    </span>
                    <div class="add-menu-copy">
                      <div class="add-menu-title">添加合集</div>
                      <div class="add-menu-desc">下载已完结番剧整季合集</div>
                    </div>
                  </div>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <el-button aria-label="刷新"
                     :loading="refreshLoading || rssStatus.running"
                     :disabled="rssStatus.running"
                     class="auto-button sub-glass-btn"
                     icon="Refresh"
                     @click="confirmRefreshAni">
            {{ rssStatus.running && rssStatus.total > 0 ? `${rssStatus.completed}/${rssStatus.total}` : '刷新' }}
          </el-button>
          <el-button aria-label="管理" @click="manageRef?.show" class="auto-button sub-glass-btn" icon="Fold">
            管理
          </el-button>
        </div>
      </div>
      <SubscriptionListView
          ref="listRef"
          :filter="filter"
          :title="title"
          @loaded="listLoaded"/>
    </div>
  </div>
</template>

<script setup>
import {onMounted, ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {DocumentAdd, FolderAdd, Plus} from "@element-plus/icons-vue";
import {useLocalStorage} from "@vueuse/core";
import SubscriptionListView from "@/view/home/SubscriptionListView.vue";
import AddView from "@/view/home/AddView.vue";
import CollectionView from "@/view/home/CollectionView.vue";
import ManageView from "@/view/home/ManageView.vue";
import PageHeaderView from "@/view/custom/PageHeaderView.vue";
import * as http from "@/js/http.js";
import {notifyRssRefreshStarted, rssStatus} from "@/js/rss-status.js";

const listRef = ref()
const addRef = ref()
const collectionRef = ref()
const manageRef = ref()
const title = ref('')
const releaseDate = ref('')
const releaseDateList = ref([])
const subscriptionTotal = ref(0)
const refreshLoading = ref(false)
const enable = useLocalStorage('select-enable', '已启用')
const enableSelect = [
  {
    label: '全部',
    fun: () => true
  },
  {
    label: '已启用',
    fun: item => item.enable
  },
  {
    label: '未启用',
    fun: item => !item.enable
  }
]
const filter = ref(() => true)

const changeFilterList = () => {
  listRef.value?.changeFilterList(title.value)
}

const selectEnable = label => {
  if (enable.value === label) {
    return
  }
  enable.value = label
  selectChange()
}

const selectChange = () => {
  filter.value = it => {
    const selectedEnable = enableSelect.find(item => item.label === enable.value)
    if (selectedEnable && !selectedEnable.fun(it)) {
      return false
    }
    if (!releaseDate.value) {
      return true
    }

    return releaseDate.value === it.releaseDate.replace(/-\d{2}$/, '')
  }
  changeFilterList()
}

const listLoaded = data => {
  releaseDateList.value = data.releaseDateList || []
  subscriptionTotal.value = data.total || 0
}

const refreshAni = () => {
  refreshLoading.value = true
  http.refreshAll()
      .then(res => {
        ElMessage.success(res.message)
        notifyRssRefreshStarted()
        listRef.value?.getList()
      })
      .finally(() => {
        refreshLoading.value = false
      })
}

// 全量刷新可能触发大量订阅请求，执行前通过模态弹窗进行确认。
const confirmRefreshAni = () => {
  ElMessageBox.confirm(
      '将立即刷新全部订阅，是否继续？',
      '刷新全部订阅',
      {
        confirmButtonText: '确认刷新',
        confirmButtonClass: 'is-text is-has-bg el-button--primary',
        cancelButtonText: '取消',
        cancelButtonClass: 'is-text is-has-bg',
        type: 'warning'
      }
  ).then(refreshAni).catch(() => {
  })
}

onMounted(() => {
  selectChange()
})
</script>

<style scoped>
.subscription-toolbar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 12px;
}

.subscription-filters,
.subscription-actions {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}

.subscription-filters {
  flex: 1;
  flex-wrap: wrap;
}

.subscription-actions {
  flex-shrink: 0;
}

.subscription-actions > * {
  margin: 0 !important;
}

.subscription-actions :deep(.el-button) {
  margin: 0;
}

.add-split-dropdown :deep(.el-button-group) {
  display: inline-flex;
}

.add-split-dropdown :deep(.el-button-group > .el-button:first-child) {
  border-radius: var(--el-border-radius-base) 0 0 var(--el-border-radius-base);
}

.add-split-dropdown :deep(.el-button-group > .el-button:last-child) {
  border-radius: 0 var(--el-border-radius-base) var(--el-border-radius-base) 0;
  padding-left: 8px;
  padding-right: 8px;
}

.add-split-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.add-split-label :deep(.el-icon + span) {
  margin-left: 0;
}

.add-menu-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 2px;
  min-width: 196px;
}

.add-menu-icon {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
}

.add-menu-icon .el-icon {
  margin: 0 !important;
}

.add-menu-icon.is-primary {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.add-menu-icon.is-accent {
  color: #a78bfa;
  background: rgba(167, 139, 250, 0.15);
}

.add-menu-copy {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
  line-height: 1.3;
}

.add-menu-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.add-menu-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.sub-glass-btn {
  border-color: var(--app-border);
  background: var(--app-surface);
}

.sub-glass-btn:hover {
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.subscription-search {
  width: 240px;
}

.subscription-select {
  width: 126px;
}

.subscription-status-pills {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.status-pill-btn {
  height: 26px;
  padding: 0 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--el-text-color-regular);
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.status-pill-btn:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}

.status-pill-btn.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

@media (max-width: 960px) {
  .subscription-toolbar {
    align-items: stretch;
    flex-direction: column;
  }

  .subscription-filters,
  .subscription-actions {
    width: 100%;
  }

  .subscription-actions {
    justify-content: flex-end;
  }

  .subscription-search {
    flex: 1 1 200px;
    width: auto;
  }

  .subscription-select {
    flex: 0 1 130px;
  }
}

@media (max-width: 560px) {
  .subscription-filters {
    gap: 6px;
  }

  .subscription-search {
    width: 100%;
    flex: 1 1 100%;
  }

  .subscription-select {
    flex: 0 0 112px;
    width: 112px;
    min-width: 0;
  }

  .subscription-status-pills {
    flex: 1 1 0;
    width: auto;
    min-width: 0;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .status-pill-btn {
    padding: 0 6px;
  }

  .subscription-actions {
    justify-content: flex-end;
    gap: 6px;
  }

  .add-split-text {
    display: none;
  }
}
</style>
