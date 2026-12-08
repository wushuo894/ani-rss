<template>
  <div class="cover-skeleton-card">
    <div class="cover-skeleton-poster sk-shimmer">
      <div v-if="showScore" class="cover-skeleton-score"/>
      <div class="cover-skeleton-overlay">
        <div class="cover-skeleton-title"/>
        <div class="cover-skeleton-subtitle"/>
      </div>
    </div>
    <div class="cover-skeleton-meta">
      <div class="cover-skeleton-meta-left">
        <div class="cover-skeleton-pill sk-shimmer"/>
        <div class="cover-skeleton-ep sk-shimmer"/>
      </div>
      <div v-if="showLastDownloadTime" class="cover-skeleton-time sk-shimmer"/>
    </div>
  </div>
</template>

<script setup>
import {showLastDownloadTime, showScore} from "@/js/global.js";
</script>

<style scoped>
.cover-skeleton-card {
  min-width: 0;
  pointer-events: none;
  user-select: none;
}

.cover-skeleton-poster {
  position: relative;
  width: 100%;
  aspect-ratio: 2 / 3;
  overflow: hidden;
  border: 1px solid var(--app-border, var(--el-border-color-light));
  border-radius: 12px;
}

.cover-skeleton-score {
  position: absolute;
  right: 8px;
  top: 8px;
  width: 42px;
  height: 22px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--el-text-color-primary) 10%, transparent);
}

.cover-skeleton-overlay {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 24px 9px 11px;
}

.cover-skeleton-title {
  width: 78%;
  height: 14px;
  border-radius: 5px;
  background: color-mix(in srgb, var(--el-text-color-primary) 12%, transparent);
}

.cover-skeleton-subtitle {
  width: 52%;
  height: 11px;
  border-radius: 5px;
  background: color-mix(in srgb, var(--el-text-color-primary) 8%, transparent);
}

.cover-skeleton-meta {
  margin-top: 7px;
  padding: 0 2px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  width: 100%;
  min-height: 20px;
}

.cover-skeleton-meta-left {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.cover-skeleton-pill {
  width: 26px;
  height: 18px;
  border-radius: 5px;
}

.cover-skeleton-ep {
  width: 34px;
  height: 12px;
  border-radius: 5px;
}

.cover-skeleton-time {
  width: 46px;
  height: 12px;
  border-radius: 5px;
}

.sk-shimmer {
  background: linear-gradient(
      90deg,
      var(--el-fill-color) 25%,
      var(--el-fill-color-light) 50%,
      var(--el-fill-color) 75%
  );
  background-size: 220% 100%;
  animation: cover-skeleton-shimmer 1.35s ease-in-out infinite;
}

@keyframes cover-skeleton-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .sk-shimmer {
    animation: none;
  }
}
</style>
