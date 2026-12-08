<template>
  <el-collapse v-model:model-value="activeName" accordion class="basic-collapse">
    <el-collapse-item v-for="section in sections" :key="section.name" :name="section.name">
      <template #title>
        <div class="basic-section-header">
          <span class="basic-section-icon" :class="`is-${section.tone}`">
            <el-icon><component :is="section.icon"/></el-icon>
          </span>
          <div class="basic-section-copy">
            <span class="basic-section-title">{{ section.title }}</span>
            <span class="basic-section-desc">{{ section.desc }}</span>
          </div>
        </div>
      </template>
      <div class="basic-section-body">
        <component :is="section.component" :config="props.config"/>
      </div>
    </el-collapse-item>
  </el-collapse>
</template>

<script setup>
import {markRaw, ref} from "vue";
import {
  Brush,
  CirclePlus,
  Connection,
  EditPen,
  Film,
  FolderOpened,
  MoreFilled,
  Refresh,
  Star
} from "@element-plus/icons-vue";
import PageView from "@/view/config/basic/PageView.vue";
import AddView from "@/view/config/basic/AddView.vue";
import RenameView from "@/view/config/basic/RenameView.vue";
import RssView from "@/view/config/basic/RssView.vue";
import TrackersView from "@/view/config/basic/TrackersView.vue";
import OtherView from "@/view/config/basic/OtherView.vue";
import BangumiView from "@/view/config/basic/BangumiView.vue";
import BackupView from "./basic/BackupView.vue";
import ScrapeView from "./basic/ScrapeView.vue";

const sections = [
  {
    name: 'page',
    title: '页面设置',
    desc: '主题配色、排序与界面展示',
    icon: markRaw(Brush),
    tone: 'primary',
    component: markRaw(PageView)
  },
  {
    name: 'add',
    title: '添加订阅',
    desc: '默认订阅参数、TMDB 标题与集数规则',
    icon: markRaw(CirclePlus),
    tone: 'emerald',
    component: markRaw(AddView)
  },
  {
    name: 'rename',
    title: '重命名设置',
    desc: '命名模板、文件名清理与字幕目录',
    icon: markRaw(EditPen),
    tone: 'amber',
    component: markRaw(RenameView)
  },
  {
    name: 'scrape',
    title: '刮削设置',
    desc: '元数据自动刮削与 TMDB 接口',
    icon: markRaw(Film),
    tone: 'violet',
    component: markRaw(ScrapeView)
  },
  {
    name: 'rss',
    title: 'RSS 设置',
    desc: '轮询频率、自动完结与异常检测',
    icon: markRaw(Refresh),
    tone: 'sky',
    component: markRaw(RssView)
  },
  {
    name: 'trackers',
    title: 'Trackers',
    desc: 'Tracker 列表与每日定时更新',
    icon: markRaw(Connection),
    tone: 'teal',
    component: markRaw(TrackersView)
  },
  {
    name: 'bangumi',
    title: 'Bangumi',
    desc: 'API 地址与 OAuth 自动点格子',
    icon: markRaw(Star),
    tone: 'rose',
    component: markRaw(BangumiView)
  },
  {
    name: 'other',
    title: '其他',
    desc: 'Webhook、镜像源、日志与缓存',
    icon: markRaw(MoreFilled),
    tone: 'slate',
    component: markRaw(OtherView)
  },
  {
    name: 'backup',
    title: '备份',
    desc: '定时自动备份与配置导入导出',
    icon: markRaw(FolderOpened),
    tone: 'indigo',
    component: markRaw(BackupView)
  }
]

let activeName = ref('page')

let props = defineProps(['config'])
</script>

<style scoped>
.basic-collapse {
  display: flex;
  flex-direction: column;
  gap: 10px;
  border: none !important;
  --el-collapse-border-color: transparent;
  --el-collapse-header-bg-color: transparent;
  --el-collapse-content-bg-color: transparent;
}

.basic-collapse :deep(.el-collapse-item) {
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: transparent;
  overflow: hidden;
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

.basic-collapse :deep(.el-collapse-item:hover) {
  border-color: var(--app-border-hover);
}

.basic-collapse :deep(.el-collapse-item.is-active) {
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, var(--app-border));
}

.basic-collapse :deep(.el-collapse-item__header) {
  height: auto;
  min-height: 54px;
  padding: 10px 14px;
  line-height: 1.35;
  border-bottom: none;
  background: var(--app-surface);
  transition: background-color 0.16s ease;
}

.basic-collapse :deep(.el-collapse-item__header:hover) {
  background: var(--app-surface-hover);
}

.basic-collapse :deep(.el-collapse-item.is-active .el-collapse-item__header) {
  border-bottom: 1px solid var(--app-border);
}

.basic-collapse :deep(.el-collapse-item__arrow) {
  margin-left: auto;
  color: var(--el-text-color-secondary);
}

.basic-collapse :deep(.el-collapse-item__wrap) {
  border-bottom: none;
  background: transparent;
}

.basic-collapse :deep(.el-collapse-item .el-collapse-item__content) {
  padding: 0;
  border: none;
  border-radius: 0;
  background-color: transparent;
}

.basic-section-header {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  padding-right: 10px;
}

.basic-section-icon {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}

.basic-section-icon.is-primary {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.basic-section-icon.is-emerald {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
}

.basic-section-icon.is-amber {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.14);
}

.basic-section-icon.is-violet {
  color: #a78bfa;
  background: rgba(167, 139, 250, 0.14);
}

.basic-section-icon.is-sky {
  color: #38bdf8;
  background: rgba(56, 189, 248, 0.14);
}

.basic-section-icon.is-teal {
  color: #2dd4bf;
  background: rgba(45, 212, 191, 0.14);
}

.basic-section-icon.is-rose {
  color: #fb7185;
  background: rgba(251, 113, 133, 0.14);
}

.basic-section-icon.is-slate {
  color: #94a3b8;
  background: rgba(148, 163, 184, 0.15);
}

.basic-section-icon.is-indigo {
  color: #818cf8;
  background: rgba(129, 140, 248, 0.15);
}

.basic-section-copy {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.basic-section-title {
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.basic-section-desc {
  font-size: 11px;
  font-weight: 400;
  color: var(--el-text-color-secondary);
}

.basic-section-body {
  padding: 14px;
}
</style>
