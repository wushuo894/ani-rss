<template>
  <canvas v-show="active" ref="canvasEl" class="ani-snowfall-canvas" aria-hidden="true"/>
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, ref, watch} from 'vue'
import {snowEffect} from '@/js/global.js'

const canvasEl = ref(null)
const mounted = ref(false)
const reducedMotion = ref(false)

let motionQuery = null
let rafId = 0
let lastTime = 0
let flakes = []
let width = 0
let height = 0
let dpr = 1

function isSnowSeason(date = new Date()) {
  const month = date.getMonth() + 1
  const day = date.getDate()
  return month === 12 || (month === 1 && day === 1)
}

const active = computed(() => {
  if (!mounted.value || reducedMotion.value) return false
  if (snowEffect.value === 'on') return true
  if (snowEffect.value === 'off') return false
  return isSnowSeason()
})

function createFlake(randomY = false) {
  const depth = Math.random()
  const radius = 1.2 + depth * 3.0
  return {
    x: Math.random() * width,
    y: randomY ? Math.random() * height : -radius * 3 - Math.random() * 40,
    radius,
    speedY: 16 + depth * 40 + Math.random() * 10,
    driftAmp: 10 + (1 - depth * 0.4) * 20,
    driftFreq: 0.45 + Math.random() * 0.65,
    phase: Math.random() * Math.PI * 2,
    opacity: 0.34 + depth * 0.5
  }
}

function resizeCanvas() {
  const canvas = canvasEl.value
  if (!canvas) return
  width = window.innerWidth || 1
  height = window.innerHeight || 1
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  canvas.width = Math.floor(width * dpr)
  canvas.height = Math.floor(height * dpr)

  const targetCount = Math.max(24, Math.min(72, Math.round((width * height) / 24000)))
  if (flakes.length < targetCount) {
    while (flakes.length < targetCount) flakes.push(createFlake(true))
  } else if (flakes.length > targetCount) {
    flakes.length = targetCount
  }
}

function drawFrame(now) {
  const canvas = canvasEl.value
  if (!canvas || !active.value || document.visibilityState === 'hidden') {
    rafId = 0
    return
  }
  const ctx = canvas.getContext('2d')
  if (!ctx) return

  const dt = lastTime ? Math.min((now - lastTime) / 1000, 0.05) : 0.016
  lastTime = now
  const elapsed = now * 0.001
  const isDark = document.documentElement.classList.contains('dark')

  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  ctx.clearRect(0, 0, width, height)

  for (let i = 0; i < flakes.length; i++) {
    const f = flakes[i]
    f.y += f.speedY * dt
    f.x += Math.sin(elapsed * f.driftFreq + f.phase) * f.driftAmp * dt

    if (f.y > height + f.radius * 3) {
      flakes[i] = createFlake(false)
      continue
    }
    if (f.x < -16) f.x = width + 16
    else if (f.x > width + 16) f.x = -16

    const grad = ctx.createRadialGradient(f.x, f.y, 0, f.x, f.y, f.radius * 1.65)
    if (isDark) {
      grad.addColorStop(0, `rgba(255, 255, 255, ${f.opacity.toFixed(3)})`)
      grad.addColorStop(0.55, `rgba(235, 245, 255, ${(f.opacity * 0.55).toFixed(3)})`)
      grad.addColorStop(1, 'rgba(255, 255, 255, 0)')
    } else {
      grad.addColorStop(0, `rgba(148, 185, 226, ${(f.opacity * 0.72).toFixed(3)})`)
      grad.addColorStop(0.55, `rgba(186, 212, 240, ${(f.opacity * 0.45).toFixed(3)})`)
      grad.addColorStop(1, 'rgba(186, 212, 240, 0)')
    }
    ctx.fillStyle = grad
    ctx.beginPath()
    ctx.arc(f.x, f.y, f.radius * 1.65, 0, Math.PI * 2)
    ctx.fill()
  }

  rafId = requestAnimationFrame(drawFrame)
}

function start() {
  if (!active.value || document.visibilityState === 'hidden') return
  resizeCanvas()
  if (!rafId) {
    lastTime = 0
    rafId = requestAnimationFrame(drawFrame)
  }
}

function stop() {
  if (rafId) {
    cancelAnimationFrame(rafId)
    rafId = 0
  }
  const canvas = canvasEl.value
  if (canvas) {
    const ctx = canvas.getContext('2d')
    ctx?.clearRect(0, 0, canvas.width, canvas.height)
  }
}

function handleVisibility() {
  if (document.visibilityState === 'hidden') {
    if (rafId) {
      cancelAnimationFrame(rafId)
      rafId = 0
    }
  } else if (active.value) {
    start()
  }
}

function handleMotionChange(event) {
  reducedMotion.value = event.matches
}

watch(active, isActive => {
  if (isActive) start()
  else stop()
}, {flush: 'post'})

onMounted(() => {
  mounted.value = true
  if (typeof window !== 'undefined' && window.matchMedia) {
    motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
    reducedMotion.value = motionQuery.matches
    motionQuery.addEventListener?.('change', handleMotionChange)
  }
  window.addEventListener('resize', resizeCanvas, {passive: true})
  document.addEventListener('visibilitychange', handleVisibility)
  if (active.value) start()
})

onBeforeUnmount(() => {
  stop()
  window.removeEventListener('resize', resizeCanvas)
  document.removeEventListener('visibilitychange', handleVisibility)
  motionQuery?.removeEventListener?.('change', handleMotionChange)
})
</script>

<style scoped>
.ani-snowfall-canvas {
  position: fixed;
  z-index: 30;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}
</style>
