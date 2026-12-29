<script setup>
import { Bell, Download, Headset, Microphone } from "@element-plus/icons-vue";

const points = [
  {
    icon: Microphone,
    title: "集中管理播客与上传任务",
    desc: "从播客、单曲上传到上传队列，一个工作台全部搞定。",
  },
  {
    icon: Bell,
    title: "自动订阅与更新检查",
    desc: "按 UP 主或收藏夹创建订阅，新视频出现时自动处理。",
  },
  {
    icon: Download,
    title: "B 站音视频下载工具",
    desc: "解析视频链接，按分 P 下载音频、视频或直链。",
  },
];
</script>

<template>
  <div class="auth-page">
    <section class="auth-showcase">
      <router-link :to="{ name: 'login' }" class="auth-brand">
        <span class="brand-mark">
          <el-icon><Headset /></el-icon>
        </span>
        <span>BiliPod</span>
      </router-link>

      <div class="showcase-copy">
        <span class="showcase-pill">B 站 → 网易云音乐播客</span>
        <h1>
          把 B 站的声音，<br />
          <em>搬进你的播客。</em>
        </h1>
        <p class="showcase-desc">
          一个更清爽的播客同步管理台。连接账号、管理订阅、跟踪上传，
          让每一次更新都按时抵达。
        </p>

        <ul class="showcase-points">
          <li v-for="point in points" :key="point.title">
            <span class="point-icon">
              <el-icon><component :is="point.icon" /></el-icon>
            </span>
            <div>
              <strong>{{ point.title }}</strong>
              <span>{{ point.desc }}</span>
            </div>
          </li>
        </ul>
      </div>

      <p class="showcase-foot">bilibili-to-netease-cloud-music · 管理台</p>
    </section>

    <section class="auth-panel">
      <div class="auth-card">
        <slot />
      </div>
      <router-link :to="{ name: 'emoji' }" class="auth-guest-link">
        先随便逛逛：B 站表情包大全 →
      </router-link>
    </section>
  </div>
</template>

<style scoped>
.auth-page {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  min-height: 100vh;
  background: #fff;
}

.auth-showcase {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 36px;
  padding: 44px 56px;
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(520px 420px at 88% 8%, rgba(255, 154, 107, 0.32), transparent 64%),
    radial-gradient(620px 520px at 0% 100%, rgba(244, 91, 134, 0.38), transparent 62%),
    linear-gradient(150deg, #151a2c 0%, #1d1830 56%, #241a2d 100%);
}

.auth-showcase::before {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
  background-size: 46px 46px;
  mask-image: linear-gradient(to bottom, rgba(0, 0, 0, 0.85), transparent 78%);
  content: "";
  pointer-events: none;
}

.auth-showcase::after {
  position: absolute;
  right: -140px;
  bottom: -160px;
  width: 420px;
  height: 420px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 50%;
  box-shadow:
    0 0 0 46px rgba(255, 255, 255, 0.025),
    0 0 0 92px rgba(255, 255, 255, 0.018);
  content: "";
  pointer-events: none;
}

.auth-brand,
.showcase-copy,
.showcase-foot {
  position: relative;
  z-index: 1;
}

.auth-brand {
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 12px;
  color: #fff;
  font-size: 20px;
  font-weight: 750;
  letter-spacing: 0.3px;
}

.auth-brand:hover {
  color: #fff;
}

.showcase-copy {
  max-width: 520px;
}

.showcase-pill {
  display: inline-flex;
  align-items: center;
  padding: 6px 13px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  color: #ffd4df;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  backdrop-filter: blur(8px);
}

.showcase-copy h1 {
  margin-top: 22px;
  font-size: clamp(34px, 3.6vw, 50px);
  font-weight: 760;
  line-height: 1.22;
  letter-spacing: -0.02em;
}

.showcase-copy h1 em {
  font-style: normal;
  background: linear-gradient(95deg, #ff9ab6 0%, #ffb48b 55%, #ffd08f 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.showcase-desc {
  max-width: 440px;
  margin-top: 18px;
  color: rgba(226, 231, 244, 0.72);
  font-size: 14.5px;
  line-height: 1.85;
}

.showcase-points {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin: 34px 0 0;
  padding: 0;
  list-style: none;
}

.showcase-points li {
  display: flex;
  align-items: flex-start;
  gap: 13px;
}

.point-icon {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.07);
  color: #ffb0c6;
  font-size: 17px;
}

.showcase-points strong,
.showcase-points span {
  display: block;
}

.showcase-points strong {
  font-size: 13.5px;
  font-weight: 620;
  color: #fff;
}

.showcase-points div > span {
  margin-top: 3px;
  color: rgba(203, 212, 232, 0.62);
  font-size: 12.5px;
  line-height: 1.6;
}

.showcase-foot {
  color: rgba(192, 202, 224, 0.45);
  font-size: 11.5px;
  letter-spacing: 0.08em;
}

.auth-panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 22px;
  padding: 40px 28px;
  background:
    radial-gradient(560px 360px at 100% 0%, rgba(244, 91, 134, 0.08), transparent 65%),
    linear-gradient(180deg, #ffffff 0%, #f7f8fc 100%);
}

.auth-card {
  width: 100%;
  max-width: 430px;
  padding: 36px 36px 32px;
  border: 1px solid var(--border);
  border-radius: 24px;
  background: #fff;
  box-shadow: 0 24px 70px rgba(23, 32, 56, 0.08);
}

.auth-guest-link {
  color: var(--text-muted);
  font-size: 12.5px;
  transition: color 0.15s ease;
}

.auth-guest-link:hover {
  color: var(--brand-strong);
}

@media (max-width: 960px) {
  .auth-page {
    grid-template-columns: 1fr;
  }

  .auth-showcase {
    display: none;
  }

  .auth-panel {
    min-height: 100vh;
    padding: 28px 18px;
  }

  .auth-card {
    padding: 30px 24px 26px;
  }
}
</style>
