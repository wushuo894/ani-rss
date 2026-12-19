export let notificationTypeList = [
    {
        name: 'TELEGRAM',
        label: 'TG 通知'
    },
    {
        name: 'MAIL',
        label: '邮箱通知'
    },
    {
        name: 'SERVER_CHAN',
        label: 'Server 酱'
    },
    {
        name: "BARK",
        label: "Bark 通知"
    },
    {
        name: 'WEB_HOOK',
        label: 'WebHook'
    },
    {
        name: 'ASTRBOT',
        label: 'AstrBot'
    },
    {
        name: 'EMBY_REFRESH',
        label: 'Emby 媒体库刷新'
    }
]

export let getLabel = (name) => {
    // 旧配置中的通知类型可能已从可选列表移除。
    return notificationTypeList.find(item => item.name === name)?.label ?? '已移除的通知类型';
}
