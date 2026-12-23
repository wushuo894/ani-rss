<template>
  <div class="security-page">
    <section class="security-block">
      <div class="security-block-heading">
        <div>
          <h4>账号与登录</h4>
          <p>管理 WebUI 登录凭据、会话有效期与登录保护策略</p>
        </div>
      </div>

      <div class="security-grid">
        <div class="security-field">
          <label class="security-field-label">用户名</label>
          <el-input v-model:model-value="props.config.login.username" autocomplete="new-password">
            <template #prefix>
              <el-icon class="el-input__icon">
                <User/>
              </el-icon>
            </template>
          </el-input>
        </div>
        <div class="security-field">
          <label class="security-field-label">密码</label>
          <el-input v-model:model-value="props.config.login.password" show-password autocomplete="new-password">
            <template #prefix>
              <el-icon class="el-input__icon">
                <Key/>
              </el-icon>
            </template>
          </el-input>
        </div>
        <div class="security-field">
          <label class="security-field-label">登录有效期</label>
          <el-input-number v-model:model-value="props.config.loginEffectiveHours" :min="0" class="full-width">
            <template #suffix>
              <span>小时</span>
            </template>
          </el-input-number>
        </div>
      </div>

      <div class="security-policies">
        <div class="security-field-label">安全策略</div>
        <div class="security-policy-grid">
          <label class="policy-chip" :class="{ 'is-checked': props.config['multiLoginForbidden'] }">
            <el-checkbox v-model="props.config['multiLoginForbidden']" label="禁止多端登录"/>
          </label>
          <label class="policy-chip" :class="{ 'is-checked': props.config.innerIP }">
            <el-checkbox v-model="props.config.innerIP" label="禁止公网访问"/>
          </label>
          <label class="policy-chip" :class="{ 'is-checked': props.config.verifyLoginIp }">
            <el-checkbox v-model="props.config.verifyLoginIp" label="IP 变更时登录失效"/>
          </label>
          <label class="policy-chip" :class="{ 'is-checked': props.config.limitLoginAttempts }">
            <el-checkbox v-model="props.config.limitLoginAttempts" label="限制尝试次数"/>
          </label>
          <label class="policy-chip" :class="{ 'is-checked': props.config.allowCors }">
            <el-checkbox v-model="props.config.allowCors" label="允许跨域"/>
          </label>
        </div>
      </div>
    </section>

    <section class="security-block">
      <div class="security-block-heading">
        <div>
          <h4>通行密钥（Passkey）</h4>
          <p>使用本机生物识别（Touch ID / Face ID / Windows Hello）或安全密钥免密登录，凭据保存在 passkeys.json</p>
        </div>
        <el-button
            type="primary"
            plain
            size="small"
            icon="Plus"
            :loading="passkeyRegistering"
            :disabled="!!passkeyUnsupportedReason"
            @click="addPasskey">
          添加通行密钥
        </el-button>
      </div>

      <el-alert
          v-if="passkeyUnsupportedReason"
          :title="passkeyUnsupportedReason"
          type="warning"
          :closable="false"
          show-icon
          class="passkey-alert"/>

      <div v-loading="passkeyLoading" class="passkey-list-wrap">
        <div v-if="!passkeyList.length" class="passkey-empty">
          暂未绑定通行密钥。点击右上角「添加通行密钥」即可为当前域名（{{ currentHostname }}）绑定。
        </div>
        <div v-else class="passkey-list">
          <div v-for="item in passkeyList" :key="item.id" class="passkey-item">
            <div class="passkey-item-main">
              <div class="passkey-item-title-row">
                <span class="passkey-item-name">{{ item.name }}</span>
                <el-tag
                    size="small"
                    :type="item.rpId === currentHostname ? 'success' : 'info'"
                    effect="plain">
                  {{ item.rpId }}
                </el-tag>
                <el-tag v-if="item.backupState" size="small" type="primary" effect="plain">
                  已同步
                </el-tag>
              </div>
              <div class="passkey-item-meta">
                <span>创建于 {{ formatTime(item.createdAt) }}</span>
                <span class="passkey-meta-dot">·</span>
                <span>{{ item.lastUsedAt ? `最近使用 ${formatTime(item.lastUsedAt)}` : '尚未使用' }}</span>
              </div>
            </div>
            <div class="passkey-item-actions">
              <el-button size="small" text bg @click="renamePasskey(item)">重命名</el-button>
              <el-button size="small" text bg type="danger" @click="deletePasskey(item)">删除</el-button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="security-block">
      <div class="security-block-heading">
        <div>
          <h4>访问控制</h4>
          <p>配置免鉴权白名单与反向代理信任列表</p>
        </div>
      </div>

      <div class="security-subblock">
        <div class="security-subblock-header">
          <div>
            <div class="security-subblock-title">IP 白名单</div>
            <p class="security-help-text">对白名单内的 IP 跳过身份验证，每行可填写一个 IP 或网段</p>
          </div>
          <el-switch v-model:model-value="props.config['ipWhitelist']"/>
        </div>
        <el-input
            class="security-mono-textarea full-width"
            type="textarea"
            resize="none"
            :autosize="{ minRows: 3, maxRows: 6 }"
            :disabled="!props.config['ipWhitelist']"
            :placeholder="'127.0.0.1\n192.168.1.0/24'"
            v-model:model-value="props.config['ipWhitelistStr']"/>
      </div>

      <div class="security-subblock">
        <div class="security-subblock-header">
          <div>
            <div class="security-subblock-title">信任的反代 IP</div>
            <p class="security-help-text">启用后将信任这些反向代理转发的客户端真实 IP 头</p>
          </div>
          <el-switch v-model="props.config.reverseProxyTrustIpListEnabled"/>
        </div>
        <el-input-tag
            v-model="props.config.reverseProxyTrustIpList"
            :disabled="!props.config.reverseProxyTrustIpListEnabled"
            placeholder="输入 IP 后回车添加"/>
      </div>
    </section>

    <section class="security-block">
      <div class="security-block-heading">
        <div>
          <h4>API Key</h4>
          <p>用于外部脚本、第三方客户端或 MCP 工具调用接口鉴权</p>
        </div>
      </div>
      <div class="security-apikey-row">
        <el-input
            v-model:model-value="props.config.apiKey"
            class="security-apikey-input"
            readonly
            placeholder="点击右侧「生成」创建 API Key">
          <template #prefix>
            <el-icon class="el-input__icon">
              <Key/>
            </el-icon>
          </template>
        </el-input>
        <div class="security-apikey-actions">
          <el-button icon="Refresh" @click="createApiKey">生成</el-button>
          <el-button type="primary" plain icon="CopyDocument" :disabled="!props.config.apiKey" @click="copy(props.config.apiKey)">
            复制
          </el-button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import {onMounted, ref} from "vue";
import {ElMessage, ElMessageBox} from "element-plus";
import {Key, User} from "@element-plus/icons-vue";
import dayjs from "dayjs";
import * as http from "@/js/http.js";
import {
  formatPasskeyError,
  getPasskeyUnsupportedReason,
  startPasskeyRegistration
} from "@/js/passkey.js";

const passkeyList = ref([])
const passkeyLoading = ref(false)
const passkeyRegistering = ref(false)
const passkeyUnsupportedReason = getPasskeyUnsupportedReason()
const currentHostname = typeof window !== 'undefined' ? window.location.hostname : ''

const formatTime = (ts) => {
  if (!ts) {
    return '-'
  }
  return dayjs(ts).format('YYYY-MM-DD HH:mm')
}

const loadPasskeys = () => {
  passkeyLoading.value = true
  http.passkeyList()
      .then(res => {
        passkeyList.value = Array.isArray(res.data) ? res.data : []
      })
      .finally(() => {
        passkeyLoading.value = false
      })
}

const addPasskey = async () => {
  if (passkeyUnsupportedReason) {
    ElMessage.warning(passkeyUnsupportedReason)
    return
  }

  let inputName = ''
  try {
    const {value} = await ElMessageBox.prompt(
        '可为这把通行密钥设置备注名（留空将自动按当前设备命名）',
        '添加通行密钥',
        {
          confirmButtonText: '继续验证',
          cancelButtonText: '取消',
          inputPlaceholder: '例如：MacBook Touch ID / iPhone'
        }
    )
    inputName = (value || '').trim()
  } catch {
    return
  }

  passkeyRegistering.value = true
  try {
    const optRes = await http.passkeyRegisterOptions()
    const {challengeId, publicKey} = optRes.data || {}
    const credential = await startPasskeyRegistration(publicKey)
    const verifyRes = await http.passkeyRegisterVerify({
      challengeId,
      name: inputName,
      attestationObject: credential.attestationObject,
      clientDataJSON: credential.clientDataJSON,
      transports: credential.transports
    })
    ElMessage.success(verifyRes.message || '通行密钥绑定成功')
    loadPasskeys()
  } catch (err) {
    if (err && err.name && err.name !== 'Error') {
      ElMessage.error(formatPasskeyError(err))
    }
  } finally {
    passkeyRegistering.value = false
  }
}

const renamePasskey = async (item) => {
  let newName = ''
  try {
    const {value} = await ElMessageBox.prompt('请输入新的通行密钥名称', '重命名通行密钥', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputValue: item.name,
      inputValidator: (v) => (v && v.trim() ? true : '名称不能为空')
    })
    newName = value.trim()
  } catch {
    return
  }

  http.passkeyRename(item.id, newName)
      .then(res => {
        ElMessage.success(res.message || '重命名成功')
        loadPasskeys()
      })
}

const deletePasskey = async (item) => {
  try {
    await ElMessageBox.confirm(
        `确定删除通行密钥「${item.name}」吗？删除后该设备将无法继续通过此通行密钥免密登录。`,
        '删除通行密钥',
        {
          confirmButtonText: '删除',
          cancelButtonText: '取消',
          type: 'warning'
        }
    )
  } catch {
    return
  }

  http.passkeyDelete(item.id)
      .then(res => {
        ElMessage.success(res.message || '删除成功')
        loadPasskeys()
      })
}

onMounted(() => {
  loadPasskeys()
})

const generateRandomString = (length) => {
  const charset = 'abcdefghijklmnopqrstuvwxyz0123456789';
  let randomString = '';
  for (let i = 0; i < length; i++) {
    const randomIndex = Math.floor(Math.random() * charset.length);
    randomString += charset[randomIndex];
  }
  return randomString;
}

const createApiKey = () => {
  props.config.apiKey = generateRandomString(64);
}

const copy = async (v) => {
  if (!v) {
    return
  }
  try {
    await navigator.clipboard.writeText(v)
    ElMessage.success('已复制')
  } catch {
    const input = document.createElement('input');
    input.value = v
    document.body.appendChild(input);
    input.select();
    document.execCommand('copy');
    document.body.removeChild(input);
    ElMessage.success('已复制')
  }
}

const props = defineProps(['config'])
</script>

<style scoped>
.security-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.security-block {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
}

.security-block-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--app-border);
}

.security-block-heading h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.security-block-heading p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.security-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 16px;
}

.security-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.security-field-label {
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.security-policies {
  margin-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.security-policy-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.policy-chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 12px;
  border-radius: 9px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.policy-chip:hover {
  border-color: var(--app-border-hover);
}

.policy-chip.is-checked {
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.security-subblock + .security-subblock {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid var(--app-border);
}

.security-subblock-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.security-subblock-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.security-help-text {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.security-mono-textarea :deep(.el-textarea__inner),
.security-apikey-input :deep(.el-input__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
}

.security-apikey-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.security-apikey-input {
  flex: 1;
  min-width: 0;
}

.security-apikey-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.security-apikey-actions .el-button {
  margin-left: 0;
}

.passkey-alert {
  margin-bottom: 12px;
}

.passkey-list-wrap {
  min-height: 44px;
}

.passkey-empty {
  padding: 14px 12px;
  border-radius: 10px;
  border: 1px dashed var(--app-border);
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.passkey-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.passkey-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 14px;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
}

.passkey-item-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.passkey-item-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.passkey-item-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  word-break: break-all;
}

.passkey-item-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.passkey-meta-dot {
  opacity: 0.5;
}

.passkey-item-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.passkey-item-actions .el-button {
  margin-left: 0;
}

@media (max-width: 700px) {
  .passkey-item {
    flex-direction: column;
    align-items: stretch;
  }

  .passkey-item-actions {
    justify-content: flex-end;
  }
}

@media (max-width: 820px) {
  .security-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 700px) {
  .security-apikey-row {
    flex-direction: column;
    align-items: stretch;
  }

  .security-apikey-actions {
    justify-content: flex-end;
  }
}
</style>
