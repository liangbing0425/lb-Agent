<template>
  <div class="home-container">
    <div class="header">
      <div class="glitch-wrapper">
        <h1 class="glitch-title">Chat GGG</h1>
      </div>
      <p class="subtitle">如果能解决你的问题，我很开心~</p>
      <div class="cyber-line"></div>
    </div>
    
    <div class="apps-container">
      <div class="login-card">
        <div class="card-glow"></div>

        <div class="mode-toggle">
          <button :class="['mode-btn', { active: mode === 'guest' }]" @click="setMode('guest')">游客</button>
          <button :class="['mode-btn', { active: mode === 'user' }]" @click="setMode('user')">用户</button>
        </div>

        <div v-if="mode === 'guest'" class="guest-view">
          <p class="guest-desc">游客身份体验，无需注册或登录<br/>临时对话，不会留下痕迹</p>

          <!-- 三球物理碰撞动画（位于按钮上方） -->
          <div class="balls-wrapper" aria-hidden="true">
            <canvas ref="ballsCanvas" class="balls-canvas" aria-hidden="true"></canvas>
          </div>

          <div class="form-actions">
            <button type="button" class="primary-btn" @click="guestEnter">立即体验</button>
            <button type="button" class="ghost-btn" @click="setMode('user')">去登录</button>
          </div>
        </div>

        <form v-else class="login-form" @submit.prevent="handleLogin">
          <div class="form-row">
            <label>账号</label>
            <input v-model="username" placeholder="输入账号" />
          </div>
          <div class="form-row">
            <label>密码</label>
            <input type="password" v-model="password" placeholder="输入密码" />
          </div>

          <div class="form-actions">
            <button type="button" class="ghost-btn" @click="setMode('guest')">返回游客</button>
            <button type="submit" class="primary-btn">用户登录</button>
          </div>

          <div v-if="error" class="error-msg">{{ error }}</div>
        </form>
      </div>
    </div>
    
    <div class="cyber-circles">
      <div class="circle circle-1"></div>
      <div class="circle circle-2"></div>
      <div class="circle circle-3"></div>
    </div>
    
    <!-- <AppFooter /> -->
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useHead } from '@vueuse/head'
import AppFooter from '../components/AppFooter.vue'

// 设置页面标题和元数据
useHead({
  title: 'Chat GGG - 首页',
  meta: [
    {
      name: 'description',
      content: '满足您的各种AI对话需求'
    },
    {
      name: 'keywords',
      content: 'AI智能体,AI应用,AI助手,智能对话,,AI超级智能体,首页'
    }
  ]
})

const router = useRouter()

// 登录表单状态
const username = ref('')
const password = ref('')
const error = ref('')
const mode = ref('guest') // 默认游客界面

const setMode = (m) => {
  mode.value = m
  error.value = ''
}

const guestEnter = () => {
  // 以游客身份进入聊天页面，可通过 query 或 localStorage 标记
  router.push({ path: '/chatIndex', query: { mode: 'guest' } })
}

const handleLogin = () => {
  error.value = ''
  if (!username.value.trim() || !password.value.trim()) {
    error.value = '请输入用户名和密码'
    return
  }
  // 模拟登录：保存用户名并跳转（真实项目应调用后端接口）
  localStorage.setItem('username', username.value.trim())
  router.push({ path: '/chatIndex', query: { user: username.value.trim() } })
}

// ------------------ Canvas 三球物理碰撞动画 ------------------
const ballsCanvas = ref(null)
let rafId = null
let ctx = null
let balls = []
let lastT = 0
const DPR = typeof window !== 'undefined' ? window.devicePixelRatio || 1 : 1

function createBalls(w, h) {
  balls = []
  const colors = ['#00f0ff', '#ff00d4', '#9000ff']
  for (let i = 0; i < 3; i++) {
    const r = Math.min(20, Math.max(12, Math.min(h * 0.18, 22)))
    const x = Math.random() * (w - 2 * r) + r
    const y = Math.random() * (h - 2 * r) + r
  // 增加初始速度范围，单位为 px/s，运动会更快
  balls.push({ x, y, vx: (Math.random() * 400 - 200), vy: (Math.random() * 400 - 200), r, color: colors[i] })
  }
  // 简单分离重叠初始位置
  for (let i = 0; i < balls.length; i++) {
    for (let j = i + 1; j < balls.length; j++) {
      const a = balls[i]
      const b = balls[j]
      const dx = b.x - a.x
      const dy = b.y - a.y
      const d = Math.hypot(dx, dy) || 1
      const minD = a.r + b.r
      if (d < minD) {
        const overlap = (minD - d) / 2
        const nx = dx / d
        const ny = dy / d
        a.x -= nx * overlap
        a.y -= ny * overlap
        b.x += nx * overlap
        b.y += ny * overlap
      }
    }
  }
}

function initCanvas() {
  const canvas = ballsCanvas.value
  if (!canvas) return
  const rect = canvas.getBoundingClientRect()
  canvas.width = Math.round(rect.width * DPR)
  canvas.height = Math.round(rect.height * DPR)
  canvas.style.width = rect.width + 'px'
  canvas.style.height = rect.height + 'px'
  ctx = canvas.getContext('2d')
  ctx.setTransform(DPR, 0, 0, DPR, 0, 0)
  createBalls(rect.width, rect.height)
}

function resolveCollision(a, b) {
  const dx = b.x - a.x
  const dy = b.y - a.y
  let dist = Math.hypot(dx, dy) || 1
  const overlap = a.r + b.r - dist
  if (overlap > 0) {
    const nx = dx / dist
    const ny = dy / dist
    const sep = overlap / 2
    a.x -= nx * sep
    a.y -= ny * sep
    b.x += nx * sep
    b.y += ny * sep
    const dvx = a.vx - b.vx
    const dvy = a.vy - b.vy
    const vn = dvx * nx + dvy * ny
    if (vn > 0) return
    const impulse = -vn // equal mass, simplified
    a.vx += impulse * nx
    a.vy += impulse * ny
    b.vx -= impulse * nx
    b.vy -= impulse * ny
  }
}

function update(dt, w, h) {
  for (const b of balls) {
    b.x += b.vx * dt
    b.y += b.vy * dt
    if (b.x - b.r < 0) { b.x = b.r; b.vx = -b.vx }
    if (b.x + b.r > w) { b.x = w - b.r; b.vx = -b.vx }
    if (b.y - b.r < 0) { b.y = b.r; b.vy = -b.vy }
    if (b.y + b.r > h) { b.y = h - b.r; b.vy = -b.vy }
    b.vx *= 0.999
    b.vy *= 0.999
  }
  for (let i = 0; i < balls.length; i++) {
    for (let j = i + 1; j < balls.length; j++) {
      resolveCollision(balls[i], balls[j])
    }
  }
}

function draw() {
  if (!ctx || !ballsCanvas.value) return
  const rect = ballsCanvas.value.getBoundingClientRect()
  ctx.clearRect(0, 0, rect.width, rect.height)
  for (const b of balls) {
    ctx.beginPath()
    ctx.fillStyle = b.color
    ctx.shadowColor = b.color
    ctx.shadowBlur = 12
    ctx.arc(b.x, b.y, b.r, 0, Math.PI * 2)
    ctx.fill()
    ctx.shadowBlur = 0
    ctx.strokeStyle = 'rgba(255,255,255,0.08)'
    ctx.lineWidth = 1
    ctx.stroke()
  }
}

function step(t) {
  if (!ballsCanvas.value) return
  if (!lastT) lastT = t
  const dt = Math.min(0.03, (t - lastT) / 1000)
  lastT = t
  const rect = ballsCanvas.value.getBoundingClientRect()
  update(dt, rect.width, rect.height)
  draw()
  rafId = requestAnimationFrame(step)
}

function startAnimation() {
  stopAnimation()
  nextTick(() => {
    initCanvas()
    lastT = 0
    rafId = requestAnimationFrame(step)
  })
}

function stopAnimation() {
  if (rafId) cancelAnimationFrame(rafId)
  rafId = null
}

function handleResize() {
  if (!ballsCanvas.value) return
  initCanvas()
}

watch(mode, (m) => {
  if (m === 'guest') startAnimation()
  else stopAnimation()
})

onMounted(() => {
  if (mode.value === 'guest') startAnimation()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  stopAnimation()
  window.removeEventListener('resize', handleResize)
})
</script>
<style>
@import url('https://fonts.googleapis.com/css2?family=Orbitron:wght@400;500;700&display=swap');

/* 全局样式变量（放到全局样式中，确保 :root 生效） */
:root {
  --neon-blue: #00f0ff;
  --neon-purple: #9000ff;
  --neon-pink: #ff00d4;
  --cyber-black: #0a0a12;
  --cyber-dark: #111122;
  --cyber-light: #edf7ff;
}
</style>

<style scoped>
.home-container {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background-color: var(--cyber-dark);
  background-image: 
    linear-gradient(0deg, rgba(8, 17, 34, 0.9), rgba(5, 8, 20, 0.9)),
    url('data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100" viewBox="0 0 100 100"><rect x="0" y="0" width="100" height="1" fill="%23111133" opacity="0.3"/><rect x="0" y="0" width="1" height="100" fill="%23111133" opacity="0.3"/></svg>');
  background-size: auto, 40px 40px;
  position: relative;
  overflow: hidden;
}

/* 赛博朋克风格标题 */
.header {
  padding: 20px 20px 20px;
  text-align: center;
  background-color: transparent;
  position: relative;
  z-index: 2;
}

.glitch-wrapper {
  position: relative;
  display: inline-block;
  margin-bottom: 20px;
}

.glitch-title {
  font-family: 'Orbitron', sans-serif;
  font-size: 3.2rem;
  font-weight: 700;
  color: var(--cyber-light);
  text-shadow: 
    0 0 5px rgba(0, 240, 255, 0.7),
    0 0 10px rgba(0, 240, 255, 0.5),
    0 0 20px rgba(0, 240, 255, 0.3);
  letter-spacing: 2px;
  position: relative;
  animation: glitch 3s infinite;
}

.glitch-title::before,
.glitch-title::after {
  content: 'Chat GGG';
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  opacity: 0.8;
}

.glitch-title::before {
  color: var(--neon-pink);
  z-index: -1;
  animation: glitch-anim 2s infinite;
}

.glitch-title::after {
  color: var(--neon-blue);
  z-index: -2;
  animation: glitch-anim-2 3s infinite;
}

.subtitle {
  font-family: 'Orbitron', sans-serif;
  font-size: 1.2rem;
  color: rgba(255, 255, 255, 0.7);
  max-width: 600px;
  margin: 0 auto 20px;
  letter-spacing: 3px;
  text-transform: uppercase;
}

.cyber-line {
  height: 2px;
  width: 80%;
  max-width: 600px;
  margin: 0 auto;
  background: linear-gradient(90deg, transparent, var(--neon-blue), transparent);
  position: relative;
}

.cyber-line::before,
.cyber-line::after {
  content: '';
  position: absolute;
  top: 50%;
  width: 10px;
  height: 10px;
  background-color: var(--neon-blue);
  border-radius: 50%;
  transform: translateY(-50%);
  box-shadow: 0 0 10px 2px var(--neon-blue);
}

.cyber-line::before {
  left: 20%;
}

.cyber-line::after {
  right: 20%;
}

.apps-container {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 50px;
  max-width: none;
  margin: 10px auto;
  padding: 0 20px;
  flex: 1;
  position: relative;
  z-index: 2;
}

.app-card {
  width: 340px;
  background-color: rgba(17, 23, 41, 0.7);
  backdrop-filter: blur(10px);
  border-radius: 16px;
  box-shadow: 
    0 8px 32px rgba(0, 240, 255, 0.2),
    inset 0 0 0 1px rgba(255, 255, 255, 0.1);
  cursor: pointer;
  transition: all 0.4s cubic-bezier(0.175, 0.885, 0.32, 1.275);
  display: flex;
  flex-direction: column;
  align-items: center;
  position: relative;
  overflow: hidden;
}

.card-glow {
  position: absolute;
  top: -50%;
  left: -50%;
  width: 200%;
  height: 200%;
  background: radial-gradient(
    circle at center,
    rgba(var(--neon-blue-rgb), 0.1) 0%,
    transparent 70%
  );
  opacity: 0;
  transition: opacity 0.5s;
  pointer-events: none;
}

.app-card:hover {
  transform: translateY(-15px) scale(1.03);
  box-shadow: 
    0 15px 50px rgba(0, 240, 255, 0.3),
    inset 0 0 0 1px rgba(0, 240, 255, 0.5);
}

.app-card:hover .card-glow {
  opacity: 1;
}

.app-icon {
  font-size: 4rem;
  margin-bottom: 25px;
  width: 90px;
  height: 90px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  position: relative;
  z-index: 1;
}

.ai-icon {
  background: linear-gradient(135deg, #ff007a, #ff5722);
  box-shadow: 0 0 20px rgba(255, 0, 122, 0.5);
}

.robot-icon {
  background: linear-gradient(135deg, #00b2ff, #4f56ff);
  box-shadow: 0 0 20px rgba(0, 178, 255, 0.5);
}

.app-info {
  text-align: center;
  margin-bottom: 30px;
  width: 100%;
}

.app-title {
  font-family: 'Orbitron', sans-serif;
  font-size: 1.6rem;
  font-weight: bold;
  color: white;
  margin-bottom: 12px;
  text-shadow: 0 0 10px rgba(0, 240, 255, 0.5);
}

.app-desc {
  font-size: 1rem;
  color: rgba(255, 255, 255, 0.7);
  line-height: 1.6;
}

.app-button {
  background: linear-gradient(90deg, #0088ff, #00b2ff);
  color: white;
  padding: 12px 28px;
  border-radius: 30px;
  font-weight: 500;
  transition: all 0.3s;
  margin-top: 20px;
  display: flex;
  align-items: center;
  position: relative;
  overflow: hidden;
  border: 1px solid rgba(0, 240, 255, 0.3);
}

.app-button::before {
  content: '';
  position: absolute;
  top: 0;
  left: -100%;
  width: 100%;
  height: 100%;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.2), transparent);
  transition: left 0.7s;
}

.app-button:hover {
  box-shadow: 0 0 15px rgba(0, 178, 255, 0.7);
  transform: scale(1.05);
}

.app-button:hover::before {
  left: 100%;
}

.btn-text {
  margin-right: 8px;
  letter-spacing: 1px;
}

.btn-icon {
  font-size: 1.2rem;
  transition: transform 0.3s;
}

.app-button:hover .btn-icon {
  transform: translateX(4px);
}

/* 登录卡片样式 */
.login-card {
  width: 420px;
  height: 300px;
  background-color: rgba(12, 18, 35, 0.75);
  backdrop-filter: blur(12px);
  border-radius: 14px;
  padding: 60px 28px 28px 28px;
  position: relative;
  box-shadow: 0 12px 40px rgba(0, 178, 255, 0.12), inset 0 0 0 1px rgba(255,255,255,0.03);
  display: flex;
  flex-direction: column;
  align-items: center;
}

.login-sub {
  color: rgba(255,255,255,0.65);
  font-size: 0.9rem;
}

/* 模式切换按钮（位于卡片左上角） */
.mode-toggle {
  position: absolute;
  top: 14px;
  left: 14px;
  display: flex;
  gap: 6px;
  z-index: 5;
}

.mode-btn {
  background: rgba(255,255,255,0.03);
  color: rgba(255,255,255,0.7);
  border: 1px solid rgba(0,240,255,0.06);
  padding: 6px 10px;
  border-radius: 8px;
  font-size: 0.85rem;
  cursor: pointer;
}

.mode-btn.active {
  background: linear-gradient(90deg, rgba(0,136,255,0.18), rgba(0,178,255,0.12));
  color: var(--cyber-light);
  box-shadow: 0 6px 20px rgba(0,178,255,0.08);
  border-color: #003366; /* 深蓝色边框 */
}

/* 登录卡片中按钮在获得焦点/选中/按下时的深蓝色边框 */
.login-card .mode-btn:focus,
.login-card .mode-btn:focus-visible,
.login-card .mode-btn:active,
.login-card .ghost-btn:focus,
.login-card .ghost-btn:focus-visible,
.login-card .ghost-btn:active,
.login-card .primary-btn:focus,
.login-card .primary-btn:focus-visible,
.login-card .primary-btn:active {
  outline: none;
  border-color: #003366 !important;
  box-shadow: 0 8px 24px rgba(0,51,102,0.14);
}

/* 给 primary 按钮在 focus 时显示细边框（primary 默认无边框） */
.login-card .primary-btn:focus,
.login-card .primary-btn:focus-visible {
  border: 1px solid #003366;
}

.guest-view .guest-desc {
  color: rgba(255,255,255,0.78);
  text-align: center;
}

/* 三球动画画布区域 */
.balls-wrapper {
  width: 100%;
  height: 120px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 8px;
  pointer-events: none; /* 不阻挡交互 */
}
.balls-canvas {
  width: 100%;
  height: 120px;
  border-radius: 8px;
  background: transparent;
  display: block;
}

.login-form {
  width: 100%;
}

.form-row {
  display: flex;
  flex-direction: column;
  margin-bottom: 12px;
}

.form-row label {
  color: rgba(255,255,255,0.7);
  margin-bottom: 6px;
  font-size: 0.85rem;
}

  /* 火柴人奔跑动画样式 */
  .runner-container {
    width: 100%;
    height: 64px;
    overflow: hidden;
    display: flex;
    align-items: center;
    justify-content: flex-start;
    margin: 6px 0 12px;
  }

  .runner-svg {
    width: 100%;
    height: 64px;
    display: block;
  }

  .runner-group {
    /* 从左到大幅超出右侧，再往回来 */
    transform: translateX(-20%);
    animation: run 3s linear infinite alternate;
  }

  .runner-group .head,
  .runner-group .torso,
  .runner-group .arm,
  .runner-group .leg {
    stroke: rgba(230,249,255,0.95);
  }

  /* 肢体摆动，使用 transform-box/fill-box 以便在 SVG 中旋转
     为保证手脚与身体贴合，分别为臂和腿设置正确的 pivot（关节）坐标 */
  .runner-group .arm,
  .runner-group .leg {
    transform-box: fill-box;
  }

  /* 手臂绕肩部（20,22）旋转 */
  .runner-group .arm {
    transform-origin: 20px 22px;
  }
  .runner-group .arm-front {
    animation: armSwing 0.28s linear infinite alternate;
  }
  .runner-group .arm-back {
    animation: armSwingBack 0.28s linear infinite alternate;
    /* 同样绕肩部 */
    transform-origin: 20px 22px;
  }

  /* 腿绕髋部/躯干底部（20,34）旋转 */
  .runner-group .leg {
    transform-origin: 20px 34px;
  }
  .runner-group .leg-front {
    animation: legSwing 0.28s linear infinite alternate;
  }
  .runner-group .leg-back {
    animation: legSwingBack 0.28s linear infinite alternate;
  }

  @keyframes run {
    from { transform: translateX(-15%); }
    to { transform: translateX(115%); }
  }

  @keyframes armSwing {
    from { transform: rotate(-20deg); }
    to { transform: rotate(30deg); }
  }
  @keyframes armSwingBack {
    from { transform: rotate(25deg); }
    to { transform: rotate(-20deg); }
  }
  @keyframes legSwing {
    from { transform: rotate(-30deg); }
    to { transform: rotate(30deg); }
  }
  @keyframes legSwingBack {
    from { transform: rotate(28deg); }
    to { transform: rotate(-28deg); }
  }

.form-row input {
  background: rgba(255,255,255,0.03);
  border: 1px solid rgba(0,240,255,0.08);
  color: white;
  padding: 10px 12px;
  border-radius: 8px;
  outline: none;
  transition: box-shadow 0.18s, border-color 0.18s;
}

.form-row input:focus {
  box-shadow: 0 0 18px rgba(0,178,255,0.08);
  border-color: rgba(0,240,255,0.35);
}

.form-actions {
  display: flex;
  gap: 12px;
  justify-content: center;
  margin-top: 8px;
}

.ghost-btn {
  background: transparent;
  color: var(--neon-blue);
  border: 1px solid rgba(0,240,255,0.18);
  padding: 10px 16px;
  border-radius: 20px;
  cursor: pointer;
}

.primary-btn {
  background: linear-gradient(90deg, #0088ff, #00b2ff);
  color: white;
  border: none;
  padding: 10px 18px;
  border-radius: 20px;
  cursor: pointer;
}

.error-msg {
  color: #ff6b6b;
  text-align: center;
  margin-top: 12px;
}

/* 背景圆圈动画 */
.cyber-circles {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  overflow: hidden;
  z-index: 1;
}

.circle {
  position: absolute;
  border-radius: 50%;
  opacity: 0.15;
}

.circle-1 {
  width: 300px;
  height: 300px;
  top: -100px;
  right: -100px;
  background: linear-gradient(135deg, var(--neon-blue), var(--neon-purple));
  animation: float 15s infinite alternate;
}

.circle-2 {
  width: 500px;
  height: 500px;
  bottom: -200px;
  left: -200px;
  background: linear-gradient(135deg, var(--neon-purple), var(--neon-pink));
  animation: float 20s infinite alternate-reverse;
}

.circle-3 {
  width: 200px;
  height: 200px;
  top: 40%;
  right: 15%;
  background: linear-gradient(135deg, var(--neon-pink), var(--neon-blue));
  animation: float 12s infinite alternate;
}

/* 动画效果 */
@keyframes float {
  0% {
    transform: translate(0, 0) rotate(0deg);
  }
  100% {
    transform: translate(50px, 50px) rotate(10deg);
  }
}

@keyframes glitch {
  0% {
    text-shadow: 
      0 0 5px rgba(0, 240, 255, 0.7),
      0 0 10px rgba(0, 240, 255, 0.5);
  }
  50% {
    text-shadow: 
      0 0 5px rgba(0, 240, 255, 0.7),
      0 0 10px rgba(0, 240, 255, 0.5),
      0 0 20px rgba(0, 240, 255, 0.3);
  }
  100% {
    text-shadow: 
      0 0 5px rgba(0, 240, 255, 0.7),
      0 0 10px rgba(0, 240, 255, 0.5);
  }
}

@keyframes glitch-anim {
  0%, 100% {
    transform: translate(0);
  }
  20% {
    transform: translate(-5px, 5px);
  }
  40% {
    transform: translate(-5px, -5px);
  }
  60% {
    transform: translate(5px, 5px);
  }
  80% {
    transform: translate(5px, -5px);
  }
}

@keyframes glitch-anim-2 {
  0%, 100% {
    transform: translate(0);
  }
  20% {
    transform: translate(3px, -3px);
  }
  40% {
    transform: translate(3px, 3px);
  }
  60% {
    transform: translate(-3px, -3px);
  }
  80% {
    transform: translate(-3px, 3px);
  }
}

/* 响应式设计 */
@media (max-width: 768px) {
  .glitch-title {
    font-size: 2.5rem;
  }
  
  .subtitle {
    font-size: 1rem;
  }
  
  .apps-container {
    gap: 30px;
    margin: 40px auto;
  }
  
  .app-card {
    width: 100%;
    max-width: 420px;
    padding: 25px;
  }
  
  .app-icon {
    font-size: 3.5rem;
    width: 80px;
    height: 80px;
  }
}

@media (max-width: 480px) {
  .header {
    padding: 50px 15px 40px;
  }
  
  .glitch-title {
    font-size: 2rem;
  }
  
  .subtitle {
    font-size: 0.9rem;
    letter-spacing: 2px;
  }
  
  .apps-container {
    margin: 30px auto;
    padding: 0 15px;
  }
  
  .app-card {
    padding: 20px;
  }
  
  .app-icon {
    font-size: 3rem;
    margin-bottom: 20px;
    width: 70px;
    height: 70px;
  }
  
  .app-title {
    font-size: 1.4rem;
  }
  
  .app-desc {
    font-size: 0.9rem;
  }
  
  .circle-1, .circle-2, .circle-3 {
    opacity: 0.1;
  }
}
</style> 