import api from "@/js/api.js";
import {md5} from "js-md5";

/**
 * 获取设置
 * @returns {Promise<unknown>}
 */
export let config = () => api.post('api/config')

/**
 * 修改设置
 * @param config 设置
 * @returns {Promise<unknown>}
 */
export let setConfig = (config) => api.post('api/setConfig', config);

/**
 * 订阅列表
 * @returns {Promise<unknown>}
 */
export let listAni = () => api.post('api/listAni')

/**
 * 添加订阅
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let addAni = (ani, override = false) => api.post(`api/addAni?override=${override}`, ani, {silent: true})

/**
 * 修改订阅
 * @param move 自动移动本地文件
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let setAni = (move, ani) => api.post(`api/setAni?move=${move}`, ani)

/**
 * 删除订阅
 * @param deleteFiles 同时删除本地文件
 * @param ids ids
 * @returns {Promise<unknown>}
 */
export let deleteAni = (deleteFiles, ids) => api.post(`api/deleteAni?deleteFiles=${deleteFiles}`, ids)

/**
 * 关于
 * @returns {Promise<unknown>}
 */
export let about = () => api.post('api/about')

/** 查询程序更新，允许后台检查静默失败。 */
export let checkUpdate = (silent = false) => api.post('api/checkUpdate', null, {silent})

/**
 * 查看 JDK 与 JVM 运行信息
 * @returns {Promise<unknown>}
 */
export let jvm = () => api.post('api/jvm')

/**
 * 更新
 * @returns {Promise<unknown>}
 */
export let update = () => api.post('api/update')

/**
 * 获取指定 RSS 数据源（mikan / anibt / ag）的番剧列表
 * @param params { source, text?, season?, year?, bgmUrl? }
 * @returns {Promise<unknown>}
 */
export let rssSourceList = (params) => api.post('api/rssSource/list', params)

/**
 * 获取指定 RSS 数据源的番剧字幕组列表
 * @param source 数据源标识（mikan / anibt / ag）
 * @param id 番剧查询凭证
 * @returns {Promise<unknown>}
 */
export let rssSourceGroups = (source, id) => api.post('api/rssSource/groups', {source, id})

/**
 * 刷新全部订阅
 * @returns {Promise<unknown>}
 */
export let refreshAll = () => api.post('api/refreshAll')

/**
 * 刷新订阅
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let refreshAni = (ani) => api.post('api/refreshAni', ani)

/**
 * 获取 RSS 刷新状态
 * @returns {Promise<unknown>}
 */
export let rssStatus = (options = {silent: true}) => api.get('api/rssStatus', options)

/**
 * 将RSS转换为订阅
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let rssToAni = (ani) => api.post('api/rssToAni', ani)

/**
 * 预览订阅
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let previewAni = (ani) => api.post('api/previewAni', ani)

/**
 * 日志
 * @returns {Promise<unknown>}
 */
export let logs = () => api.post('api/logs')

/**
 * 清理日志
 * @returns {Promise<unknown>}
 */
export let clearLogs = () => api.post('api/clearLogs')

/**
 * 获取TMDB标题
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let getThemoviedbName = (ani) => api.post('api/getThemoviedbName', ani)

/**
 * 获取TMDB剧集组
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let getThemoviedbGroup = (ani) => api.post('api/getThemoviedbGroup', ani)

/**
 * 测试通知
 * @param notificationConfig 通知设置
 * @returns {Promise<unknown>}
 */
export let testNotification = (notificationConfig) => api.post('api/testNotification', notificationConfig)

/**
 * 获取已加载的通知插件列表
 * @returns {Promise<unknown>}
 */
export let notificationPlugins = () => api.post('api/notificationPlugins')

/**
 * 新的通知
 * @returns {Promise<unknown>}
 */
export let newNotification = () => api.post('api/newNotification')

/**
 * 获取BGM标题
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let getBgmTitle = (ani) => api.post('api/getBgmTitle', ani)


/**
 * 搜索BGM条目
 * @param name 关键词
 * @returns {Promise<unknown>}
 */
export let searchBgm = (name) => api.post(`api/searchBgm?name=${name}`)

/**
 * 代理测试
 * @param url url
 * @param config 设置
 * @returns {Promise<unknown>}
 */
export let testProxy = (url, config) => api.post(`api/testProxy?url=${url}`, config)

/**
 * 下载列表
 * @returns {Promise<unknown>}
 */
export let torrentsInfos = () => api.post('api/torrentsInfos')

/**
 * 订单号校验
 * @param config 设置
 * @returns {Promise<unknown>}
 */
export let verifyNo = (config) => api.post('api/verifyNo', config)

/**
 * 更新总集数
 * @param force 强制
 * @param ids ids
 * @returns {Promise<unknown>}
 */
export let updateTotalEpisodeNumber = (force, ids) => api.post(`api/updateTotalEpisodeNumber?force=${force}`, ids)

/**
 * 批量刮削
 * @param force 强制
 * @param ids ids
 * @returns {Promise<unknown>}
 */
export let batchScrape = (force, ids) => api.post(`api/batchScrape?force=${force}`, ids)

/**
 * 批量 启用/禁用 订阅
 * @param value true/false
 * @param ids ids
 * @returns {Promise<unknown>}
 */
export let batchEnable = (value, ids) => api.post(`api/batchEnable?value=${value}`, ids)

/**
 * 导入订阅
 * @param anis 订阅列表
 * @returns {Promise<unknown>}
 */
export let importAni = (anis) => api.post('api/importAni', anis)

/** 重启服务。 */
export let restart = () => api.post('api/service/restart')

/** 关闭服务。 */
export let shutdown = () => api.post('api/service/stop')

/**
 * 刷新封面
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let refreshCover = (ani) => api.post('api/refreshCover', ani)

/**
 * 获取评分
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let rate = (ani) => api.post('api/rate', ani)

/**
 * 进行评分
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let setRate = (ani) => api.post('api/setRate', ani)

/**
 * 获取下载位置
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let downloadPath = (ani) => api.post('api/downloadPath', ani)

/**
 * 刮削
 * @param force 强制 true/false
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let scrape = (force, ani) => api.post(`api/scrape?force=${force}`, ani)

/**
 * 获取当前BGM账号信息
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let meBgm = (ani) => api.post('api/meBgm', ani)

/**
 * 更新trackers
 * @param config 设置
 * @returns {Promise<unknown>}
 */
export let trackersUpdate = (config) => api.post('api/trackersUpdate', config)

/**
 * 获取Emby媒体库
 * @param config 设置
 * @returns {Promise<unknown>}
 */
export let getEmbyViews = (config) => api.post('api/getEmbyViews', config)

/**
 * 清理缓存
 * @returns {Promise<unknown>}
 */
export let clearCache = () => api.post('api/clearCache')

/**
 * 下载器测试
 * @param config 设置
 * @returns {Promise<unknown>}
 */
/**
 * 获取已注册的下载器列表（含外部插件）
 * @returns {Promise<unknown>}
 */
export let downloadTools = () => api.post('api/downloadTools')

/**
 * 获取已加载的下载器插件元信息列表
 * @returns {Promise<unknown>}
 */
export let downloadPlugins = () => api.post('api/downloadPlugins')

/**
 * 获取插件源与本地已安装插件列表
 * @param refresh 是否强制刷新远程插件源缓存
 * @returns {Promise<unknown>}
 */
export let plugins = (refresh = false) => api.post(`api/plugins?refresh=${refresh}`)

/**
 * 安装或更新插件
 * @param plugin 插件信息
 * @returns {Promise<unknown>}
 */
export let installPlugin = (plugin) => api.post('api/plugins/install', plugin)

/**
 * 一键更新所有存在新版本的已安装插件
 * @returns {Promise<unknown>}
 */
export let updateAllPlugins = () => api.post('api/plugins/updateAll')

/**
 * 卸载本地插件
 * @param filename 插件 JAR 文件名
 * @returns {Promise<unknown>}
 */
export let deletePlugin = (filename) => api.post(`api/plugins/delete?filename=${encodeURIComponent(filename)}`)

export let downloadLoginTest = (config) => api.post('api/downloadLoginTest', config)

/**
 * 获取TG最近消息
 * @param notificationConfig 通知配置
 * @returns {Promise<unknown>}
 */
export let getTgUpdates = (notificationConfig) => api.post('api/getTgUpdates', notificationConfig)

/**
 * 登录
 * @param user
 * @returns {Promise<unknown>}
 */
export let login = (user) => {
    user = JSON.parse(JSON.stringify(user))
    user.password = md5(user.password)
    return api.post('api/login', user)
}

/**
 * 测试IP白名单
 * @returns {Promise<Response>}
 */
export let testIpWhitelist = () => fetch('api/testIpWhitelist', {method: 'post'}).then(res => res.json())

/**
 * 获取视频列表
 * @param ani 订阅
 * @returns {Promise<unknown>}
 */
export let playList = (ani) => api.post('api/playList', ani)

/**
 * 获取番剧播放详情（本地刮削优先，缺失回退订阅数据）
 * @param ani 订阅（id 或 url）
 * @returns {Promise<unknown>}
 */
export let playDetail = (ani) => api.post('api/playDetail', ani)

/**
 * 开始下载合集
 * @param info 合集
 * @returns {Promise<unknown>}
 */
export let startCollection = (info) => api.post('api/startCollection', info)

/**
 * 预览合集
 * @param info 合集
 * @returns {Promise<unknown>}
 */
export let previewCollection = (info) => api.post('api/previewCollection', info)

/**
 * 获取合集字幕组
 * @param info 合集
 * @returns {Promise<unknown>}
 */
export let getCollectionSubgroup = (info) => api.post('api/getCollectionSubgroup', info)

/**
 * 将指定id的BGM番剧转换为订阅
 * @param id BGM的ID
 * @returns {Promise<unknown>}
 */
export let getAniBySubjectId = (id) => api.post(`api/getAniBySubjectId?id=${id}`)

/**
 * 删除缓存的种子
 * @param id 订阅id
 * @param hash 种子hash
 * @returns {Promise<unknown>}
 */
export let deleteTorrent = (id, hash) => api.post(`api/deleteTorrent?id=${id}&hash=${hash}`)

export let ping = () => api.get("api/ping")

/**
 * 获取在线主题列表
 * @param refresh 是否强制刷新
 * @returns {Promise<unknown>}
 */
export let themes = (refresh = false) => api.get(`api/themes?refresh=${refresh}`)

/**
 * 获取插件源配置
 */
export let pluginSources = () => api.post('api/plugins/sources')

/**
 * 保存第三方插件源配置
 */
export let savePluginSources = (sources) => api.post('api/plugins/sources/save', sources)

/**
 * 查询当前域名 Passkey 可用状态
 */
export let passkeyStatus = () => api.post('api/passkey/status', null, {silent: true})

/**
 * 获取 Passkey 登录选项
 */
export let passkeyLoginOptions = () => api.post('api/passkey/login/options')

/**
 * 校验 Passkey 登录断言
 */
export let passkeyLoginVerify = (payload) => api.post('api/passkey/login/verify', payload)

/**
 * 获取已绑定的 Passkey 列表
 */
export let passkeyList = () => api.post('api/passkey/list')

/**
 * 获取 Passkey 注册选项
 */
export let passkeyRegisterOptions = () => api.post('api/passkey/register/options')

/**
 * 校验并保存 Passkey
 */
export let passkeyRegisterVerify = (payload) => api.post('api/passkey/register/verify', payload)

/**
 * 重命名 Passkey
 */
export let passkeyRename = (id, name) => api.post('api/passkey/rename', {id, name})

/**
 * 删除 Passkey
 */
export let passkeyDelete = (id) => api.post('api/passkey/delete', {id})
