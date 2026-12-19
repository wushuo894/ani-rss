import {computed, ref} from "vue";
import * as http from "@/js/http.js";

const DEFAULT_STATUS = {
    running: false,
    total: 0,
    completed: 0,
    currentTitle: ''
}

/** 全局 RSS 刷新状态快照 */
export const rssStatus = ref({...DEFAULT_STATUS})

let pollTimer = null
let activeConsumers = 0
let inFlight = false
let wasRunning = false

const scheduleNextPoll = () => {
    clearTimeout(pollTimer)
    if (activeConsumers <= 0 || document.hidden) {
        return
    }
    // 刷新中 1 秒高频同步，空闲时 10 秒低频检测
    const interval = rssStatus.value.running ? 1000 : 10000
    pollTimer = setTimeout(fetchRssStatus, interval)
}

export const fetchRssStatus = async () => {
    if (inFlight) {
        return rssStatus.value
    }
    inFlight = true
    try {
        const res = await http.rssStatus({silent: true})
        const next = {...DEFAULT_STATUS, ...(res?.data || {})}
        const prevRunning = wasRunning
        wasRunning = Boolean(next.running)
        rssStatus.value = next

        // 刷新刚完成时自动同步订阅列表
        if (prevRunning && !wasRunning) {
            window.$reLoadList?.()
        }
    } catch {
        // 静默忽略轮询异常，等待下次调度重试
    } finally {
        inFlight = false
        scheduleNextPoll()
    }
    return rssStatus.value
}

const handleVisibilityChange = () => {
    if (document.hidden) {
        clearTimeout(pollTimer)
    } else if (activeConsumers > 0) {
        fetchRssStatus()
    }
}

/** 启动全局 RSS 状态轮询 */
export const startRssStatusPolling = () => {
    activeConsumers++
    if (activeConsumers === 1) {
        document.addEventListener('visibilitychange', handleVisibilityChange)
        fetchRssStatus()
    }
}

/** 停止全局 RSS 状态轮询 */
export const stopRssStatusPolling = () => {
    activeConsumers = Math.max(0, activeConsumers - 1)
    if (activeConsumers === 0) {
        clearTimeout(pollTimer)
        pollTimer = null
        document.removeEventListener('visibilitychange', handleVisibilityChange)
    }
}

/** 手动触发刷新后立刻拉取一次状态 */
export const notifyRssRefreshStarted = () => {
    clearTimeout(pollTimer)
    setTimeout(fetchRssStatus, 250)
}

export const rssPercent = computed(() => {
    const total = Number(rssStatus.value.total) || 0
    const completed = Number(rssStatus.value.completed) || 0
    if (total <= 0) {
        return 0
    }
    return Math.min(100, Math.round((completed / total) * 100))
})
