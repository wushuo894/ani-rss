import {ElLoading, ElMessage} from "element-plus";
import {authorization} from "@/js/global.js";
import * as http from "@/js/http.js";

const sleep = (ms) => new Promise(resolve => setTimeout(resolve, ms));

/**
 * 静默探测后端存活状态，并读取当前进程实例标识
 */
const probePing = async (timeoutMs = 3000) => {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
        const res = await fetch(`api/ping?_=${Date.now()}`, {
            method: 'GET',
            cache: 'no-store',
            signal: controller.signal
        });
        if (!res.ok) {
            return {ok: false, instanceId: ''};
        }
        const json = await res.json();
        const ok = json?.code >= 200 && json?.code < 300;
        const instanceId = typeof json?.data === 'string' ? json.data : '';
        return {ok, instanceId};
    } catch {
        return {ok: false, instanceId: ''};
    } finally {
        clearTimeout(timer);
    }
};

/**
 * 统一等待后端重启就绪后自动刷新页面
 *
 * 判定重启完成条件（满足其一）：
 * 1. 新响应返回了与重启前不同的 instanceId（最精准，避免命中延迟退出的旧进程）；
 * 2. 兼容无 instanceId 的旧版后端：观察到服务断开后再次恢复响应 200。
 */
export const waitForRestart = async ({
    previousInstanceId = '',
    text = '正在重启 ANI-RSS，等待服务恢复…',
    initialDelayMs = 2000,
    intervalMs = 1500,
    timeoutMs = 120000,
    clearAuth = true
} = {}) => {
    const loading = ElLoading.service({
        lock: true,
        text,
        background: 'rgba(15, 23, 42, 0.55)'
    });

    const deadline = Date.now() + timeoutMs;
    let sawDisconnect = false;

    try {
        await sleep(initialDelayMs);

        while (Date.now() < deadline) {
            const {ok, instanceId} = await probePing();
            if (!ok) {
                sawDisconnect = true;
            } else {
                const isNewInstance = previousInstanceId && instanceId && instanceId !== previousInstanceId;
                const recoveredAfterDown = sawDisconnect && (!previousInstanceId || !instanceId || instanceId !== previousInstanceId);
                if (isNewInstance || recoveredAfterDown) {
                    if (clearAuth) {
                        authorization.value = '';
                    }
                    loading.setText('服务已恢复，正在刷新页面…');
                    await sleep(300);
                    location.reload();
                    return true;
                }
            }
            await sleep(intervalMs);
        }

        ElMessage.error('等待服务重启超时，请手动刷新页面检查服务状态');
        return false;
    } finally {
        loading.close();
    }
};

/**
 * 执行会触发服务端重启的操作，并在新实例恢复后自动刷新页面
 */
export const runAndWaitForRestart = async (action, {
    text = '正在重启 ANI-RSS，等待服务恢复…',
    fallbackMessage = '正在重启服务…',
    shouldWait = () => true,
    ...waitOptions
} = {}) => {
    const {ok, instanceId: previousInstanceId} = await probePing(2000);
    const res = await action();
    if (!shouldWait(res)) {
        if (res?.message) {
            ElMessage.error(res.message);
        }
        return false;
    }
    ElMessage.success(res?.message || fallbackMessage);
    return await waitForRestart({
        previousInstanceId: ok ? previousInstanceId : '',
        text,
        ...waitOptions
    });
};

/**
 * 统一触发服务重启并等待恢复刷新
 */
export const restartService = (options = {}) => {
    return runAndWaitForRestart(() => http.stop(0), options);
};
