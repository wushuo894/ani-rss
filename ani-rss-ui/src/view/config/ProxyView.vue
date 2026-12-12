<template>
  <div class="proxy-page">
    <section class="proxy-header" :class="{ 'is-enabled': props.config.proxy }">
      <div class="proxy-header-copy">
        <div class="proxy-title-row">
          <h3>网络代理</h3>
          <span class="proxy-status-pill" :class="{ 'is-enabled': props.config.proxy }">
            <span class="proxy-status-dot"/>
            {{ props.config.proxy ? '已启用' : '未启用' }}
          </span>
        </div>
        <p class="proxy-desc">
          配置 HTTP / SOCKS 代理服务器与分流域名列表，用于访问 RSS 源、Bangumi 或 TMDB 等服务。
        </p>
      </div>
      <div class="proxy-header-switch">
        <el-switch v-model:model-value="props.config.proxy"/>
      </div>
    </section>

    <section class="proxy-block" :class="{ 'is-disabled': !props.config.proxy }">
      <div class="proxy-block-heading proxy-server-heading">
        <div class="proxy-heading-copy">
          <h4>服务器配置</h4>
          <span>代理主机地址、鉴权与分流域名</span>
        </div>
        <span v-if="proxyEndpointPreview" class="proxy-endpoint-pill" :title="proxyEndpointPreview">
          <span class="proxy-endpoint-dot"/>
          {{ proxyEndpointPreview }}
        </span>
      </div>

      <div class="proxy-subcard">
        <div class="proxy-subcard-head">
          <span class="proxy-subcard-title">连接与鉴权</span>
          <div class="proxy-port-presets">
            <span class="proxy-presets-label">常用端口</span>
            <button
                v-for="port in commonPorts"
                :key="port"
                type="button"
                class="proxy-port-chip"
                :class="{ 'is-active': Number(props.config.proxyPort) === port }"
                :disabled="!props.config.proxy"
                @click="props.config.proxyPort = port">
              {{ port }}
            </button>
          </div>
        </div>

        <div class="proxy-endpoint-row">
          <div class="proxy-field proxy-field-type">
            <label class="proxy-field-label">协议类型</label>
            <el-select
                v-model="proxyType"
                :disabled="!props.config.proxy"
                class="full-width">
              <el-option
                  v-for="item in proxyTypeOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"/>
            </el-select>
          </div>
          <div class="proxy-field">
            <label class="proxy-field-label">主机 / IP</label>
            <el-input
                v-model.trim="props.config.proxyHost"
                :disabled="!props.config.proxy"
                placeholder="127.0.0.1 或 192.168.0.x"
                clearable>
              <template #prefix>
                <el-icon class="el-input__icon">
                  <Connection/>
                </el-icon>
              </template>
            </el-input>
          </div>
          <div class="proxy-field proxy-field-port">
            <label class="proxy-field-label">端口</label>
            <el-input-number
                v-model:model-value="props.config.proxyPort"
                :disabled="!props.config.proxy"
                :controls="false"
                :min="1"
                :max="65535"
                placeholder="7890"
                class="full-width proxy-port-input"/>
          </div>
        </div>

        <div class="proxy-auth-row">
          <div class="proxy-field">
            <label class="proxy-field-label">
              用户名
              <span class="proxy-optional-tag">可选</span>
            </label>
            <el-input
                v-model.trim="props.config.proxyUsername"
                :disabled="!props.config.proxy"
                placeholder="无鉴权可留空"
                autocomplete="new-password"
                clearable>
              <template #prefix>
                <el-icon class="el-input__icon">
                  <User/>
                </el-icon>
              </template>
            </el-input>
          </div>
          <div class="proxy-field">
            <label class="proxy-field-label">
              密码
              <span class="proxy-optional-tag">可选</span>
            </label>
            <el-input
                v-model.trim="props.config.proxyPassword"
                :disabled="!props.config.proxy"
                placeholder="无鉴权可留空"
                show-password
                autocomplete="new-password">
              <template #prefix>
                <el-icon class="el-input__icon">
                  <Key/>
                </el-icon>
              </template>
            </el-input>
          </div>
        </div>
        <div class="proxy-auth-tip">
          <el-icon><InfoFilled/></el-icon>
          <span>修改代理用户名或密码后，需先点击「保存」才会对连通性测试和后续请求生效。</span>
        </div>
      </div>

      <div class="proxy-subcard proxy-domains-card">
        <div class="proxy-subcard-head">
          <div class="proxy-domains-title">
            <span class="proxy-subcard-title">代理域名列表</span>
            <span class="proxy-count-pill">{{ domainList.length }} 条规则</span>
          </div>
          <div class="proxy-mode-tabs">
            <button
                type="button"
                class="proxy-mode-btn"
                :class="{ 'is-active': domainEditMode === 'tags' }"
                @click="domainEditMode = 'tags'">
              标签视图
            </button>
            <button
                type="button"
                class="proxy-mode-btn"
                :class="{ 'is-active': domainEditMode === 'text' }"
                @click="domainEditMode = 'text'">
              文本编辑
            </button>
          </div>
        </div>

        <template v-if="domainEditMode === 'tags'">
          <div class="proxy-domain-add-bar">
            <el-input
                v-model.trim="newDomain"
                size="small"
                :disabled="!props.config.proxy"
                placeholder="输入域名回车添加（自动匹配子域名，如 bgm.tv、tmdb.org）"
                clearable
                @keyup.enter="addDomain"/>
            <el-button
                size="small"
                type="primary"
                plain
                icon="Plus"
                :disabled="!props.config.proxy || !newDomain"
                @click="addDomain">
              添加
            </el-button>
          </div>

          <div v-if="domainList.length" class="proxy-domain-tags">
            <span
                v-for="domain in domainList"
                :key="domain"
                class="proxy-domain-chip">
              <span class="proxy-domain-text">{{ domain }}</span>
              <button
                  type="button"
                  class="proxy-domain-remove"
                  :disabled="!props.config.proxy"
                  title="移除域名"
                  @click="removeDomain(domain)">
                <el-icon><Close/></el-icon>
              </button>
            </span>
          </div>
          <div v-else class="proxy-domain-empty">
            未配置代理域名，留空时所有请求均不走代理
          </div>
        </template>

        <template v-else>
          <el-input
              class="proxy-textarea full-width"
              type="textarea"
              resize="none"
              :autosize="{ minRows: 5, maxRows: 10 }"
              placeholder="每行一个域名，例如：&#10;mikanani.me&#10;mikanime.tv&#10;*tmdb.org&#10;bgm.tv"
              v-model="props.config.proxyList"
              :disabled="!props.config.proxy"/>
          <div class="proxy-textarea-foot">
            <span>每行一个域名，默认自动匹配该域名及其子域名</span>
          </div>
        </template>
      </div>
    </section>

    <section class="proxy-block">
      <div class="proxy-block-heading proxy-test-heading">
        <div class="proxy-test-title-group">
          <h4>连通性测试</h4>
          <span v-if="testedCount > 0" class="proxy-summary-pill" :class="{ 'is-all-ok': okCount === testedCount }">
            {{ okCount }} / {{ testedCount }} 可达
          </span>
        </div>
        <el-button
            type="primary"
            size="small"
            icon="Refresh"
            :loading="testingAll"
            @click="testAllSites">
          {{ testingAll ? '测试中…' : '测试全部' }}
        </el-button>
      </div>

      <div class="proxy-site-grid">
        <div
            v-for="site in sites"
            :key="site.url"
            class="proxy-site-card"
            :class="`is-${site.state}`">
          <div class="site-card-top">
            <div class="site-identity">
              <span class="site-logo">
                <img
                    v-if="site.logo"
                    v-show="site.logoLoaded"
                    :src="site.logo"
                    :alt="site.label"
                    referrerpolicy="no-referrer"
                    @load="site.logoLoaded = true"/>
                <span v-if="!site.logoLoaded" class="site-logo-text">{{ site.label.charAt(0).toUpperCase() }}</span>
              </span>
              <div class="site-meta">
                <span class="site-name">{{ site.label }}</span>
                <span class="site-host" :title="site.url">{{ formatUrlLabel(site.url) }}</span>
              </div>
            </div>

            <div class="site-card-actions">
              <button
                  v-if="site.custom"
                  type="button"
                  class="site-icon-btn is-remove"
                  title="移除站点"
                  @click="removeCustomSite(site.url)">
                <el-icon><Close/></el-icon>
              </button>
              <button
                  type="button"
                  class="site-icon-btn"
                  :disabled="site.loading"
                  title="测试此站点"
                  @click="testSite(site)">
                <el-icon :class="{ 'is-spinning': site.loading }"><RefreshRight/></el-icon>
              </button>
            </div>
          </div>

          <div class="site-card-bottom">
            <el-tooltip
                :disabled="!(site.state === 'error' && site.error)"
                :content="site.error"
                placement="top">
              <span class="site-status-pill" :class="`is-${site.state}`">
                <span class="site-status-dot"/>
                <template v-if="site.state === 'success'">HTTP {{ site.status }}</template>
                <template v-else-if="site.state === 'error'">
                  {{ site.status > 0 ? `HTTP ${site.status}` : '连接失败' }}
                </template>
                <template v-else-if="site.state === 'testing'">测速中…</template>
                <template v-else>未测试</template>
              </span>
            </el-tooltip>

            <span
                v-if="Number.isFinite(site.time)"
                class="site-latency"
                :class="latencyTone(site.time)">
              {{ site.time }} ms
            </span>
            <span v-else class="site-latency is-idle">—</span>
          </div>
        </div>
        <div class="proxy-auth-tip">
          <el-icon><InfoFilled/></el-icon>
          <span>修改代理用户名或密码后，需先点击「保存」才会对连通性测试和后续请求生效。</span>
        </div>
      </div>

      <div class="proxy-custom-bar">
        <el-input
            v-model.trim="customUrl"
            placeholder="输入自定义网址添加到列表并测试（如 https://example.com）"
            clearable
            @keyup.enter="addAndTestCustom"/>
        <el-button
            bg
            text
            icon="Plus"
            :disabled="!customUrl"
            @click="addAndTestCustom">
          添加并测试
        </el-button>
      </div>
    </section>
  </div>
</template>

<script setup>
import {computed, ref} from "vue";
import {ElMessage} from "element-plus";
import {Close, Connection, InfoFilled, Key, RefreshRight, User} from "@element-plus/icons-vue";
import {testProxy} from "@/js/http.js";
import {base64Encode} from "@/js/global.js";
import mikanIcon from "@/icon/icon-Mikan.png";
import nyaaIcon from "@/icon/icon-Nyaa.png";
import acgRipIcon from "@/icon/icon-ACGRIP.png";
import githubIcon from "@/icon/icon-GitHub.png";
import googleIcon from "@/icon/icon-Google.png";
import bangumiIcon from "@/icon/icon-Bangumi.png";
import tmdbIcon from "@/icon/icon-TMDB.png";

const faviconOf = url => {
  try {
    return `${new URL(url).origin}/favicon.ico`
  } catch {
    return ''
  }
}

const createSite = (label, url, {custom = false, logo = faviconOf(url)} = {}) => ({
  label,
  url,
  custom,
  logo,
  logoLoaded: false,
  loading: false,
  state: 'idle', // idle | testing | success | error
  status: 0,
  time: null,
  error: ''
})

const sites = ref([
  createSite('Mikan', 'https://mikanani.me', {logo: mikanIcon}),
  createSite('Mikan TV', 'https://mikanime.tv', {logo: mikanIcon}),
  createSite('Nyaa', 'https://nyaa.si', {logo: nyaaIcon}),
  createSite('ACG.RIP', 'https://acg.rip', {logo: acgRipIcon}),
  createSite('GitHub', 'https://github.com', {logo: githubIcon}),
  createSite('Google', 'https://www.google.com', {logo: googleIcon}),
  createSite('Bangumi', 'https://bgm.tv', {logo: bangumiIcon}),
  createSite('TMDB', 'https://www.themoviedb.org', {logo: tmdbIcon})
])

const commonPorts = [7890, 7897, 8080, 10808, 10809]
const proxyTypeOptions = [
  {label: 'HTTP', value: 'HTTP'},
  {label: 'SOCKS', value: 'SOCKS'}
]
const domainEditMode = ref('tags')
const newDomain = ref('')

// 兼容旧配置未初始化 proxyType 的情况，默认回退 HTTP
const proxyType = computed({
  get: () => props.config?.proxyType || 'HTTP',
  set: (value) => {
    props.config.proxyType = value
  }
})

// 实时拼接当前代理地址预览，便于核对协议、主机、端口与鉴权信息
const proxyEndpointPreview = computed(() => {
  const host = (props.config?.proxyHost || '').trim()
  const port = props.config?.proxyPort
  if (!host) {
    return ''
  }
  const scheme = proxyType.value === 'SOCKS' ? 'socks5' : 'http'
  const user = (props.config?.proxyUsername || '').trim()
  const auth = user ? `${user}@` : ''
  return `${scheme}://${auth}${host}${port ? `:${port}` : ''}`
})

// 将多行域名文本解析为去重后的标签列表
const domainList = computed(() => {
  const raw = props.config?.proxyList || ''
  const seen = new Set()
  return raw
      .split(/\r?\n/)
      .map(line => line.trim())
      .filter(line => {
        if (!line || seen.has(line)) return false
        seen.add(line)
        return true
      })
})

const normalizeDomainInput = (raw) => {
  const text = (raw || '').trim().toLowerCase()
  if (!text) {
    return ''
  }
  if (/^https?:\/\//i.test(text)) {
    try {
      return new URL(text).hostname.toLowerCase()
    } catch {
      return text
    }
  }
  return text.split('/')[0]
}

const addDomain = () => {
  const value = normalizeDomainInput(newDomain.value)
  if (!value) {
    return
  }
  if (domainList.value.includes(value)) {
    ElMessage.info('该域名已在列表中')
    newDomain.value = ''
    return
  }
  const next = [...domainList.value, value]
  props.config.proxyList = next.join('\n')
  newDomain.value = ''
}

const removeDomain = (target) => {
  const next = domainList.value.filter(item => item !== target)
  props.config.proxyList = next.join('\n')
}

const customUrl = ref('')
const testingAll = ref(false)

const testedCount = computed(() => sites.value.filter(s => s.state === 'success' || s.state === 'error').length)
const okCount = computed(() => sites.value.filter(s => s.state === 'success').length)

const formatUrlLabel = value => {
  try {
    return new URL(normalizeUrl(value)).hostname
  } catch {
    return value
  }
}

const normalizeUrl = value => {
  const text = (value || '').trim()
  if (!text) {
    return ''
  }
  return /^https?:\/\//i.test(text) ? text : `https://${text}`
}

const latencyTone = (ms) => {
  if (ms < 300) {
    return 'is-fast'
  }
  if (ms < 1000) {
    return 'is-mid'
  }
  return 'is-slow'
}

const testSite = async (site, {silent = false} = {}) => {
  const targetUrl = normalizeUrl(site.url)
  if (!targetUrl) {
    return
  }
  site.loading = true
  site.state = 'testing'
  site.status = 0
  site.time = null
  site.error = ''

  try {
    const res = await testProxy(base64Encode(targetUrl), props.config)
    const data = res.data || {}
    const status = Number(data.status || 0)
    const time = Number(data.time)
    site.status = status
    site.time = Number.isFinite(time) ? time : null
    if (status > 0 && status < 400) {
      site.state = 'success'
      if (!silent) {
        ElMessage.success(`${site.label} 连接成功 (${site.time ?? '--'} ms)`)
      }
    } else {
      site.state = 'error'
      site.error = data.title || (status > 0 ? `HTTP ${status}` : '响应异常')
      if (!silent) {
        ElMessage.warning(`${site.label} 响应异常`)
      }
    }
  } catch (err) {
    site.state = 'error'
    site.error = err?.message || '连接失败'
  } finally {
    site.loading = false
  }
}

const testAllSites = async () => {
  if (testingAll.value) {
    return
  }
  testingAll.value = true
  try {
    await Promise.allSettled(sites.value.map(site => testSite(site, {silent: true})))
    ElMessage.success(`批量测试完成：${okCount.value} / ${sites.value.length} 可达`)
  } finally {
    testingAll.value = false
  }
}

const addAndTestCustom = () => {
  const normalized = normalizeUrl(customUrl.value)
  if (!normalized) {
    return
  }
  let target = sites.value.find(s => s.url === normalized)
  if (!target) {
    sites.value.push(createSite(formatUrlLabel(normalized), normalized, {custom: true}))
    target = sites.value[sites.value.length - 1]
  }
  customUrl.value = ''
  testSite(target)
}

const removeCustomSite = (targetUrl) => {
  sites.value = sites.value.filter(s => s.url !== targetUrl)
}

const props = defineProps(['config'])
</script>

<style scoped>
.proxy-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.proxy-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: border-color 0.2s ease, background-color 0.2s ease;
}

.proxy-header.is-enabled {
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
  background:
      radial-gradient(320px circle at 0% 0%, color-mix(in srgb, var(--el-color-primary) 12%, transparent), transparent 68%),
      var(--el-fill-color-lighter);
}

.proxy-header-copy {
  min-width: 0;
  flex: 1;
}

.proxy-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.proxy-title-row h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.4;
}

.proxy-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border: 1px solid var(--app-border);
}

.proxy-status-pill.is-enabled {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border-color: rgba(52, 211, 153, 0.28);
}

.proxy-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.proxy-desc {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.55;
  color: var(--el-text-color-secondary);
}

.proxy-header-switch {
  flex-shrink: 0;
}

.proxy-block {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  transition: opacity 0.2s ease;
}

.proxy-block.is-disabled {
  opacity: 0.62;
}

.proxy-block-heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--app-border);
}

.proxy-block-heading h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.proxy-block-heading span {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.proxy-server-heading {
  align-items: center;
}

.proxy-heading-copy {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px 10px;
}

.proxy-endpoint-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11.5px;
  font-weight: 550;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 11%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 26%, transparent);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.proxy-endpoint-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  flex-shrink: 0;
}

.proxy-subcard {
  padding: 14px 16px;
  border-radius: 11px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.proxy-domains-card {
  margin-top: 12px;
}

.proxy-subcard-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.proxy-subcard-title {
  font-size: 12.5px;
  font-weight: 650;
  color: var(--el-text-color-primary);
}

.proxy-port-presets {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
}

.proxy-presets-label {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
  margin-right: 2px;
}

.proxy-port-chip {
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-secondary);
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  transition: border-color 0.15s ease, color 0.15s ease, background-color 0.15s ease;
}

.proxy-port-chip:hover:not(:disabled) {
  color: var(--el-color-primary);
  border-color: color-mix(in srgb, var(--el-color-primary) 36%, transparent);
}

.proxy-port-chip.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 34%, transparent);
}

.proxy-port-chip:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.proxy-endpoint-row {
  display: grid;
  grid-template-columns: 124px minmax(0, 1fr) 136px;
  gap: 12px;
}

.proxy-auth-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.proxy-auth-tip {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}

.proxy-auth-tip .el-icon {
  color: var(--el-color-warning);
  flex-shrink: 0;
}

.proxy-field {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.proxy-field-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 550;
  color: var(--el-text-color-secondary);
}

.proxy-optional-tag {
  display: inline-flex;
  align-items: center;
  height: 17px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 500;
  color: var(--el-text-color-placeholder);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.proxy-port-input :deep(.el-input__inner) {
  text-align: left;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-variant-numeric: tabular-nums;
}

.proxy-domains-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.proxy-count-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.proxy-mode-tabs {
  display: inline-flex;
  align-items: center;
  padding: 2px;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  gap: 2px;
}

.proxy-mode-btn {
  height: 22px;
  padding: 0 9px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--el-text-color-secondary);
  font-size: 11px;
  font-weight: 550;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.proxy-mode-btn:hover {
  color: var(--el-text-color-primary);
}

.proxy-mode-btn.is-active {
  color: var(--el-color-primary);
  font-weight: 650;
  background: color-mix(in srgb, var(--el-color-primary) 14%, transparent);
}

.proxy-domain-add-bar {
  display: flex;
  align-items: center;
  gap: 8px;
}

.proxy-domain-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  max-height: 180px;
  overflow-y: auto;
  padding: 2px 0;
}

.proxy-domain-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 6px 0 10px;
  border-radius: 7px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11.5px;
  color: var(--el-text-color-primary);
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.proxy-domain-chip:hover {
  border-color: var(--app-border-hover);
}

.proxy-domain-chip.is-wildcard {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}

.proxy-domain-remove {
  width: 16px;
  height: 16px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  cursor: pointer;
  transition: color 0.15s ease, background-color 0.15s ease;
}

.proxy-domain-remove:hover:not(:disabled) {
  color: var(--el-color-danger);
  background: rgba(248, 113, 113, 0.14);
}

.proxy-domain-remove:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.proxy-domain-empty {
  padding: 16px 12px;
  border-radius: 9px;
  border: 1px dashed var(--app-border);
  text-align: center;
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

.proxy-textarea :deep(.el-textarea__inner) {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  line-height: 1.65;
  padding: 10px 12px;
}

.proxy-textarea-foot {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
}

.proxy-textarea-foot code {
  padding: 1px 5px;
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
}

.proxy-test-heading {
  align-items: center;
}

.proxy-test-title-group {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.proxy-summary-pill {
  display: inline-flex;
  align-items: center;
  height: 21px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #f59e0b;
  background: rgba(245, 158, 11, 0.14);
  border: 1px solid rgba(245, 158, 11, 0.28);
}

.proxy-summary-pill.is-all-ok {
  color: #34d399;
  background: rgba(52, 211, 153, 0.14);
  border-color: rgba(52, 211, 153, 0.28);
}

.proxy-site-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(225px, 1fr));
  gap: 10px;
}

.proxy-site-card {
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid var(--app-border);
  background: var(--app-surface);
  transition: transform 0.16s ease, border-color 0.16s ease, background-color 0.16s ease;
}

.proxy-site-card:hover {
  transform: translateY(-1px);
  border-color: var(--app-border-hover);
  background: var(--app-surface-hover);
}

.proxy-site-card.is-success {
  border-color: rgba(52, 211, 153, 0.28);
  background:
      radial-gradient(180px circle at 0% 100%, rgba(52, 211, 153, 0.1), transparent 72%),
      var(--app-surface);
}

.proxy-site-card.is-error {
  border-color: rgba(248, 113, 113, 0.3);
  background:
      radial-gradient(180px circle at 0% 100%, rgba(248, 113, 113, 0.1), transparent 72%),
      var(--app-surface);
}

.site-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.site-identity {
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 10px;
}

.site-logo {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 10px;
  border: 1px solid var(--app-border);
  background: #fff;
}

.site-logo img {
  width: 22px;
  height: 22px;
  object-fit: contain;
}

.site-logo-text {
  font-size: 15px;
  font-weight: 700;
  color: var(--el-color-primary);
}

.site-meta {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.site-name {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13.5px;
  font-weight: 650;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.site-host {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.site-card-actions {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.site-icon-btn {
  width: 28px;
  height: 28px;
  padding: 0;
  border-radius: 8px;
  border: 1px solid var(--app-border);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13.5px;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease, color 0.15s ease, opacity 0.15s ease;
}

.site-icon-btn:hover:not(:disabled) {
  color: var(--el-color-primary);
  border-color: color-mix(in srgb, var(--el-color-primary) 36%, transparent);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.site-icon-btn:disabled {
  opacity: 0.6;
  cursor: wait;
}

.site-icon-btn.is-remove:hover {
  color: var(--el-color-danger);
  border-color: rgba(248, 113, 113, 0.4);
  background: rgba(248, 113, 113, 0.1);
}

.is-spinning {
  animation: proxy-spin 0.9s linear infinite;
}

@keyframes proxy-spin {
  to {
    transform: rotate(360deg);
  }
}

.site-card-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--app-border);
}

.site-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  line-height: 1;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--app-border);
}

.site-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  flex-shrink: 0;
}

.site-status-pill.is-testing {
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 26%, transparent);
}

.site-status-pill.is-success {
  color: #34d399;
  background: rgba(52, 211, 153, 0.13);
  border-color: rgba(52, 211, 153, 0.26);
}

.site-status-pill.is-error {
  color: #f87171;
  background: rgba(248, 113, 113, 0.13);
  border-color: rgba(248, 113, 113, 0.28);
}

.site-latency {
  font-family: "SFMono-Regular", "JetBrains Mono", Consolas, monospace;
  font-size: 12px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.site-latency.is-idle {
  color: var(--el-text-color-placeholder);
  font-weight: 500;
}

.site-latency.is-fast {
  color: #34d399;
}

.site-latency.is-mid {
  color: #f59e0b;
}

.site-latency.is-slow {
  color: #f87171;
}

.proxy-custom-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--app-border);
}

@media (max-width: 640px) {
  .proxy-endpoint-row,
  .proxy-auth-row,
  .proxy-site-grid {
    grid-template-columns: 1fr;
  }

  .proxy-custom-bar {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
