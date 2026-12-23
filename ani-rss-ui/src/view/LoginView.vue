<template>
  <div class="login-shell">
    <div id="login-page" class="login-main">
      <div class="login-card">
        <div class="login-brand">
          <div class="login-logo-wrap">
            <img src="/public/icon.svg" class="login-logo" alt="ANI-RSS"/>
          </div>
          <h1 class="login-title">ANI-RSS</h1>
          <p class="login-subtitle">自动追番 · 订阅 · 下载与刮削</p>
        </div>

        <el-form
            class="login-form"
            @submit.prevent
            @keyup.enter="login">
          <div class="login-field">
            <label class="login-field-label">用户名</label>
            <el-input
                v-model.trim="user.username"
                size="large"
                placeholder="请输入用户名"
                autocomplete="username">
              <template #prefix>
                <el-icon class="el-input__icon">
                  <User/>
                </el-icon>
              </template>
            </el-input>
          </div>

          <div class="login-field">
            <label class="login-field-label">密码</label>
            <el-input
                v-model.trim="user.password"
                size="large"
                show-password
                placeholder="请输入密码"
                autocomplete="current-password">
              <template #prefix>
                <el-icon class="el-input__icon">
                  <Key/>
                </el-icon>
              </template>
            </el-input>
          </div>

          <div class="login-options">
            <el-checkbox v-model:model-value="rememberThePassword.remember">记住密码</el-checkbox>
          </div>

          <el-button
              class="login-submit-btn"
              type="primary"
              size="large"
              :loading="loading"
              icon="Right"
              @click="login">
            登录
          </el-button>

          <template v-if="passkeyAvailable">
            <div class="login-divider">
              <span>或</span>
            </div>
            <el-button
                class="login-passkey-btn"
                size="large"
                :loading="passkeyLoading"
                @click="loginWithPasskey">
              <el-icon class="el-icon--left">
                <Key/>
              </el-icon>
              使用通行密钥登录
            </el-button>
          </template>
        </el-form>
      </div>
    </div>

    <footer class="login-footer">
      <el-link
          class="footer-link"
          type="default"
          underline="never"
          href="https://docs.wushuo.top"
          target="_blank">
        使用文档
      </el-link>
      <span class="footer-dot">·</span>
      <el-link
          class="footer-link"
          type="default"
          underline="never"
          href="https://github.com/wushuo894/ani-rss"
          target="_blank">
        GitHub
      </el-link>
    </footer>
  </div>
</template>

<script setup>
import {onMounted, ref} from "vue";
import * as http from "@/js/http.js";
import {
  formatPasskeyError,
  getPasskeyUnsupportedReason,
  startPasskeyAuthentication
} from "@/js/passkey.js";
import {Key, User} from "@element-plus/icons-vue";
import {ElMessage} from "element-plus";
import {authorization, rememberThePassword} from "@/js/global.js";

let loading = ref(false)
let passkeyLoading = ref(false)
let passkeyAvailable = ref(false)

let user = ref({
  username: '',
  password: ''
})

/**
 * 登录
 */
let login = () => {
  let {username, password} = user.value;

  if (!password || !username) {
    ElMessage.error('请输入账号与密码')
    return
  }

  loading.value = true

  http.login(user.value)
      .then(res => {
        // 记住密码
        if (rememberThePassword.value.remember) {
          rememberThePassword.value.username = username
          rememberThePassword.value.password = password
        } else {
          rememberThePassword.value.username = ''
          rememberThePassword.value.password = ''
        }

        authorization.value = res.data
      })
      .finally(() => {
        loading.value = false
      })
}

/**
 * 测试是否处于白名单
 */
let test = () => {
  if (authorization.value) {
    return
  }
  http.testIpWhitelist()
      .then(res => {
        if (res.code === 200) {
          authorization.value = new Date().getTime() + '';
          return
        }
        authorization.value = ''
      })
}

/**
 * 查询当前域名是否已绑定 Passkey
 */
let checkPasskeyStatus = () => {
  if (getPasskeyUnsupportedReason()) {
    passkeyAvailable.value = false
    return
  }
  http.passkeyStatus()
      .then(res => {
        passkeyAvailable.value = Boolean(res?.data?.available && res?.data?.hasPasskey)
      })
      .catch(() => {
        passkeyAvailable.value = false
      })
}

/**
 * 使用 Passkey 登录
 */
let loginWithPasskey = async () => {
  if (passkeyLoading.value) {
    return
  }
  passkeyLoading.value = true
  try {
    const optRes = await http.passkeyLoginOptions()
    const {challengeId, publicKey} = optRes.data || {}
    const assertion = await startPasskeyAuthentication(publicKey)
    const verifyRes = await http.passkeyLoginVerify({
      challengeId,
      ...assertion
    })
    authorization.value = verifyRes.data
  } catch (err) {
    // 后端错误已由 api.js 统一提示，这里仅兜底浏览器 WebAuthn 异常
    if (err && err.name && err.name !== 'Error') {
      ElMessage.error(formatPasskeyError(err))
    }
  } finally {
    passkeyLoading.value = false
  }
}

onMounted(() => {
  test()
  checkPasskeyStatus()
  let {remember, username, password} = rememberThePassword.value;
  if (remember && username && password) {
    user.value.username = username
    user.value.password = password
  }
})
</script>

<style scoped>
.login-shell {
  width: 100%;
  min-height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  align-items: center;
  padding: 24px 16px 20px;
  box-sizing: border-box;
}

.login-main {
  flex: 1;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.login-card {
  width: min(392px, 100%);
  padding: 32px 28px 28px;
  border-radius: 18px;
  border: 1px solid var(--app-border);
  background:
      radial-gradient(320px circle at 50% -10%, color-mix(in srgb, var(--el-color-primary) 16%, transparent), transparent 70%),
      var(--app-surface-strong);
  box-shadow: var(--app-inner-highlight), 0 18px 46px rgba(0, 0, 0, 0.22);
  box-sizing: border-box;
}

.login-brand {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  margin-bottom: 26px;
}

.login-logo-wrap {
  width: 68px;
  height: 68px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 18px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  box-shadow: 0 10px 24px rgba(232, 104, 67, 0.18);
  margin-bottom: 14px;
}

.login-logo {
  width: 48px;
  height: 48px;
  display: block;
}

.login-title {
  margin: 0;
  font-size: 22px;
  font-weight: 750;
  letter-spacing: -0.02em;
  color: var(--el-text-color-primary);
  line-height: 1.2;
}

.login-subtitle {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.login-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.login-field-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.login-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: -2px;
}

.login-submit-btn {
  width: 100%;
  height: 42px;
  margin-top: 4px;
  font-size: 14px;
  font-weight: 600;
  border-radius: 11px;
}

.login-divider {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 2px 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.login-divider::before,
.login-divider::after {
  content: "";
  flex: 1;
  height: 1px;
  background: var(--app-border);
}

.login-passkey-btn {
  width: 100%;
  height: 42px;
  margin-left: 0;
  font-size: 14px;
  font-weight: 550;
  border-radius: 11px;
}

.login-footer {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding-top: 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.footer-link {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.footer-link:hover {
  color: var(--el-color-primary);
}

.footer-dot {
  opacity: 0.45;
}

@media (max-width: 450px) {
  .login-card {
    padding: 26px 20px 22px;
    border-radius: 16px;
  }
}
</style>
