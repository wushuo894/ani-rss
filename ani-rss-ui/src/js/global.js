import {useColorMode, useDark, useDebounceFn, useEventListener, useLocalStorage} from "@vueuse/core";

/**
 * 保存登录信息
 */
let rememberThePassword = useLocalStorage('rememberThePassword', {
    remember: false,
    username: '',
    password: ''
})

/**
 * 令牌
 */
const authorization = useLocalStorage('authorization', '')

/**
 * 主题管理
 */
const {store} = useColorMode()

/**
 * 最大内容宽度
 */
const maxContentWidth = useLocalStorage('max-content-width', 3200);

/**
 * 显示评分
 */
const showScore = useLocalStorage('show-score', true)

/**
 * 按星期展示
 */
const showWeek = useLocalStorage("show-week", true)

/**
 * 点击订阅封面时执行的操作
 */
const coverClickAction = useLocalStorage('cover-click-action', 'playlist')

/**
 * 启动页
 */
const startupPage = useLocalStorage('startup-page', '/home')

/**
 * 显示更新时间
 */
const showLastDownloadTime = useLocalStorage("show-last-download-time", true);

/**
 * 圣诞节雪花效果
 */
const snowEffect = useLocalStorage('snow-effect', 'auto')

/**
 * 强调色
 */
const color = useLocalStorage('--el-color-primary', '#409eff')

/**
 * 改动强调色
 */
const colorChange = (v) => {
    const el = document.documentElement
    el.style.setProperty('--el-color-primary', v)
}

/**
 * 主题初始化
 */
const initTheme = () => {
    /**
     * 夜间模式
     */
    useDark({
        onChanged: dark => {
            // 自动根据夜间模式修改沉浸式状态栏
            const meta = document.getElementById('themeColorMeta');
            if (meta) {
                meta.content = dark ? '#0b0e14' : '#f4f6fa';
            }
        }
    })

    // 修改强调色
    colorChange(color.value)
}

/**
 * 布局初始化
 */
const initLayout = () => {
    let app = document.querySelector('#app');

    // 设置最大布局宽度
    maxContentWidth.value = Math.max(maxContentWidth.value, 1200)

    app
        .style.maxWidth = `${maxContentWidth.value}px`

    const el = document.documentElement
    el.style.setProperty('--max-content-width', `${maxContentWidth.value}px`)

}

/**
 * 初始化
 */
const init = () => {
    initTheme()
    initLayout()
}

/**
 * 当页面大小变化时重新计算一下布局
 * 对方法做节流处理
 */
useEventListener(window, 'resize', useDebounceFn(initLayout, 500))

const base64Encode = s => {
    const encoder = new TextEncoder();
    const data = encoder.encode(s);
    return window.btoa(String.fromCharCode(...data));
}

const getBaseUrl = () => {
    const {protocol, host, pathname} = location
    return `${protocol}//${host}${pathname}`
}

const toApiUrl = (path, params) => {
    const url = new URL(getBaseUrl())
    url.pathname += path
    url.search = new URLSearchParams(params).toString()
    return url.toString();
}

const proxyImage = imgUrl => {
    return toApiUrl('api/proxyImage', {
        imgUrl: base64Encode(imgUrl),
        s: authorization.value
    })
}

const toApiFile = filename => {
    return toApiUrl('api/file', {
        filename: base64Encode(filename),
        s: authorization.value
    })
}

/**
 * 立即切换主题样式表（保持在 custom.css 之前，避免覆盖自定义 CSS）
 */
const applyThemeUrl = (url = '', t) => {
    const rawUrl = (url || '').trim()
    const existingLinks = Array.from(
        document.querySelectorAll('link[data-ani-rss-theme], link[rel="stylesheet"][href*="/api/theme.css"]')
    )

    if (!rawUrl) {
        existingLinks.forEach(link => link.remove())
        return
    }

    const timestamp = t ?? Date.now()
    const separator = rawUrl.includes('?') ? '&' : '?'
    const nextUrl = `${rawUrl}${separator}t=${timestamp}`

    if (existingLinks.length === 1 && existingLinks[0].getAttribute('href') === nextUrl) {
        return
    }

    const nextLink = document.createElement('link')
    nextLink.rel = 'stylesheet'
    nextLink.href = nextUrl
    nextLink.dataset.aniRssTheme = 'true'

    const cleanup = () => {
        existingLinks.forEach(link => {
            if (link !== nextLink) {
                link.remove()
            }
        })
    }

    nextLink.addEventListener('load', cleanup, {once: true})
    nextLink.addEventListener('error', cleanup, {once: true})

    const anchor = existingLinks[existingLinks.length - 1]
    if (anchor && anchor.parentNode) {
        anchor.parentNode.insertBefore(nextLink, anchor.nextSibling)
    } else {
        const customCssLink = document.querySelector('link[rel="stylesheet"][href*="/api/custom.css"]')
        if (customCssLink && customCssLink.parentNode) {
            customCssLink.parentNode.insertBefore(nextLink, customCssLink)
        } else {
            document.head.appendChild(nextLink)
        }
    }
}

export {
    rememberThePassword,
    authorization,
    store,
    maxContentWidth,
    showScore,
    showWeek,
    coverClickAction,
    startupPage,
    showLastDownloadTime,
    snowEffect,
    color,
    colorChange,
    applyThemeUrl,
    init,
    initTheme,
    initLayout,
    base64Encode,
    toApiUrl,
    proxyImage,
    toApiFile,
    getBaseUrl
};
