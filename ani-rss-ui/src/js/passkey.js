/**
 * Passkey (WebAuthn) 浏览器端封装工具
 */

/**
 * 判断当前环境是否支持 WebAuthn Passkey
 */
export function isPasskeySupported() {
    if (typeof window === 'undefined') {
        return false
    }
    if (!window.isSecureContext) {
        return false
    }
    return typeof window.PublicKeyCredential !== 'undefined'
        && typeof navigator !== 'undefined'
        && !!navigator.credentials
}

/**
 * 判断主机名是否为纯 IP（WebAuthn 规范不允许纯 IP 作为 RP ID）
 */
function isIpHostname(hostname) {
    if (!hostname) {
        return false
    }
    // IPv4
    if (/^\d{1,3}(\.\d{1,3}){3}$/.test(hostname)) {
        return true
    }
    // IPv6 (含方括号)
    return hostname.includes(':')
}

/**
 * 获取当前环境不可用 Passkey 的友好提示，若可用则返回空字符串
 */
export function getPasskeyUnsupportedReason() {
    if (typeof window === 'undefined') {
        return '当前环境不支持通行密钥'
    }
    if (isIpHostname(window.location.hostname)) {
        return 'Passkey 仅支持通过 HTTPS 域名或 localhost 访问，不支持 IP 地址'
    }
    if (!window.isSecureContext) {
        return 'Passkey 需要在 HTTPS 或 localhost 安全上下文下使用'
    }
    if (typeof window.PublicKeyCredential === 'undefined' || !navigator.credentials) {
        return '当前浏览器不支持 WebAuthn 通行密钥'
    }
    return ''
}

/**
 * Base64URL 字符串转 Uint8Array
 */
export function base64urlToBuffer(base64url) {
    const padding = '='.repeat((4 - (base64url.length % 4)) % 4)
    const base64 = (base64url + padding).replace(/-/g, '+').replace(/_/g, '/')
    const raw = atob(base64)
    const bytes = new Uint8Array(raw.length)
    for (let i = 0; i < raw.length; i++) {
        bytes[i] = raw.charCodeAt(i)
    }
    return bytes
}

/**
 * ArrayBuffer / TypedArray 转 Base64URL 字符串（无填充）
 */
export function bufferToBase64url(buffer) {
    const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer)
    let binary = ''
    for (let i = 0; i < bytes.byteLength; i++) {
        binary += String.fromCharCode(bytes[i])
    }
    return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

/**
 * 发起浏览器 Passkey 注册
 * @param {object} publicKeyOptions 后端返回的 publicKey 配置
 */
export async function startPasskeyRegistration(publicKeyOptions) {
    const publicKey = {
        ...publicKeyOptions,
        challenge: base64urlToBuffer(publicKeyOptions.challenge),
        user: {
            ...publicKeyOptions.user,
            id: base64urlToBuffer(publicKeyOptions.user.id)
        },
        excludeCredentials: (publicKeyOptions.excludeCredentials || []).map(item => ({
            ...item,
            id: base64urlToBuffer(item.id)
        }))
    }

    const credential = await navigator.credentials.create({publicKey})
    if (!credential) {
        throw new Error('未获取到通行密钥凭据')
    }

    const response = credential.response
    const transports = typeof response.getTransports === 'function'
        ? response.getTransports()
        : []

    return {
        credentialId: bufferToBase64url(credential.rawId),
        attestationObject: bufferToBase64url(response.attestationObject),
        clientDataJSON: bufferToBase64url(response.clientDataJSON),
        transports
    }
}

/**
 * 发起浏览器 Passkey 登录验证
 * @param {object} publicKeyOptions 后端返回的 publicKey 配置
 */
export async function startPasskeyAuthentication(publicKeyOptions) {
    const publicKey = {
        ...publicKeyOptions,
        challenge: base64urlToBuffer(publicKeyOptions.challenge),
        allowCredentials: (publicKeyOptions.allowCredentials || []).map(item => ({
            ...item,
            id: base64urlToBuffer(item.id)
        }))
    }

    const assertion = await navigator.credentials.get({publicKey})
    if (!assertion) {
        throw new Error('未获取到通行密钥验证结果')
    }

    const response = assertion.response
    return {
        credentialId: bufferToBase64url(assertion.rawId),
        authenticatorData: bufferToBase64url(response.authenticatorData),
        clientDataJSON: bufferToBase64url(response.clientDataJSON),
        signature: bufferToBase64url(response.signature),
        userHandle: response.userHandle ? bufferToBase64url(response.userHandle) : ''
    }
}

/**
 * 将 WebAuthn 浏览器异常转换为中文提示
 */
export function formatPasskeyError(err) {
    if (!err) {
        return '操作失败'
    }
    const name = err.name || ''
    if (name === 'NotAllowedError') {
        return '已取消验证或操作超时'
    }
    if (name === 'InvalidStateError') {
        return '当前设备已绑定过该通行密钥'
    }
    if (name === 'SecurityError') {
        return '当前访问地址不符合 Passkey 安全上下文要求（需 HTTPS 域名或 localhost）'
    }
    if (name === 'NotSupportedError') {
        return '当前设备或浏览器不支持所请求的认证方式'
    }
    return err.message || '通行密钥操作失败'
}
