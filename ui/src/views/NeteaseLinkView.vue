<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  Iphone,
  Link,
  Loading,
  Refresh,
  RefreshRight,
  Timer,
  View,
  Warning,
} from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  checkNetmusicQr,
  getNetmusicCookieExpire,
  getNetmusicLoginStatus,
  getNetmusicQrCode,
  refreshNetmusicCookie,
  setNetmusicCookie,
} from "@/api/netmusic";

const loading = ref(false);
const saving = ref(false);
const refreshingCookie = ref(false);
const profile = ref(null);
const tutorialVisible = ref(false);
const cookieExpireAt = ref(0);
const now = ref(Date.now());

const cookieExpireKnown = computed(() => cookieExpireAt.value > 0);
const cookieRemainingMs = computed(() =>
  cookieExpireKnown.value ? cookieExpireAt.value - now.value : null,
);
const cookieExpireText = computed(() => {
  if (!cookieExpireKnown.value) return "未知";
  return formatDateTime(cookieExpireAt.value);
});
const cookieRemainingText = computed(() => {
  if (!cookieExpireKnown.value) return "刷新 Cookie 或重新登录后同步过期时间";
  const diff = cookieRemainingMs.value;
  if (diff <= 0) return "Cookie 已过期，请刷新或重新登录";
  const totalSeconds = Math.floor(diff / 1000);
  const days = Math.floor(totalSeconds / 86400);
  const hours = Math.floor((totalSeconds % 86400) / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const parts = [];
  if (days > 0) parts.push(`${days} 天`);
  if (days > 0 || hours > 0) parts.push(`${hours} 小时`);
  parts.push(`${minutes} 分`);
  parts.push(`${seconds} 秒`);
  return `剩余 ${parts.join(" ")}`;
});
const cookieExpireTag = computed(() => {
  if (!cookieExpireKnown.value) return { type: "info", label: "未知" };
  const diff = cookieRemainingMs.value;
  if (diff <= 0) return { type: "danger", label: "已过期" };
  if (diff <= 3 * 24 * 60 * 60 * 1000) {
    return { type: "warning", label: "即将过期" };
  }
  return { type: "success", label: "有效" };
});
const qrVisible = ref(false);
const qrImage = ref("");
const qrKey = ref("");
const qrStatus = ref("");
const qrLoading = ref(false);

let pollTimer = null;
let pollingBusy = false;
let clockTimer = null;

const form = reactive({
  MUSIC_A_T: "",
  MUSIC_U: "",
  MUSIC_R_T: "",
});

function formatDateTime(timestamp) {
  const date = new Date(timestamp);
  const pad = (value) => String(value).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

function startClock() {
  if (clockTimer) {
    window.clearInterval(clockTimer);
  }
  now.value = Date.now();
  clockTimer = window.setInterval(() => {
    now.value = Date.now();
  }, 1000);
}

function stopClock() {
  if (clockTimer) {
    window.clearInterval(clockTimer);
    clockTimer = null;
  }
}

async function loadCookieExpire() {
  try {
    const res = await getNetmusicCookieExpire();
    if (res?.code === 0) {
      cookieExpireAt.value = Number(res.data?.expireAt) || 0;
    }
  } catch {
    // 过期时间获取失败不阻塞登录状态展示
  }
}

async function handleRefreshCookie() {
  if (refreshingCookie.value) return;
  refreshingCookie.value = true;
  try {
    const res = await refreshNetmusicCookie();
    if (res?.code !== 0) {
      throw new Error(res?.message || "刷新 Cookie 失败");
    }
    if (res.data?.expireAt) {
      cookieExpireAt.value = Number(res.data.expireAt) || 0;
    } else {
      await loadCookieExpire();
    }
    now.value = Date.now();
    ElMessage.success(res?.message || "Cookie 刷新成功");
  } catch (error) {
    ElMessage.error(error?.message || "刷新 Cookie 失败");
  } finally {
    refreshingCookie.value = false;
  }
}

async function loadStatus() {
  loading.value = true;
  try {
    const res = await getNetmusicLoginStatus();
    if (res?.code === 0) {
      profile.value = res.data?.profile ?? null;
    } else {
      profile.value = null;
      ElMessage.error(res?.message || "获取网易云登录状态失败");
    }
  } catch (error) {
    profile.value = null;
    ElMessage.error(error?.message || "获取网易云登录状态失败");
  } finally {
    loading.value = false;
  }
}

function stopPolling() {
  if (pollTimer) {
    window.clearInterval(pollTimer);
    pollTimer = null;
  }
  pollingBusy = false;
}

function startPolling(key) {
  stopPolling();
  pollTimer = window.setInterval(async () => {
    if (pollingBusy || !key) return;
    pollingBusy = true;
    try {
      const res = await checkNetmusicQr({ key, timestamp: Date.now() });
      if (!qrVisible.value || qrKey.value !== key) return;
      if (res?.code !== 0) {
        stopPolling();
        qrStatus.value =
          res?.message || "获取扫码状态失败，请重新获取二维码";
        return;
      }
      const payload = res?.data;
      const rawCode = payload?.code;
      const code =
        rawCode === undefined || rawCode === null || rawCode === ""
          ? NaN
          : Number(rawCode);
      const message = payload?.message || payload?.msg || "";

      if (!Number.isFinite(code)) {
        qrStatus.value = message || "等待扫码结果…";
        return;
      }

      if (code === 800) {
        stopPolling();
        qrStatus.value = message || "二维码已过期，请重新获取二维码";
      } else if (code === 801) {
        qrStatus.value = "请使用网易云音乐 App 扫描二维码";
      } else if (code === 802) {
        qrStatus.value = "已扫码，请在手机上确认登录";
      } else if (code === 803) {
        stopPolling();
        qrStatus.value = "登录成功，正在同步账号信息…";
        ElMessage.success(message || "网易云账号登录成功");
        qrVisible.value = false;
        await Promise.all([loadStatus(), loadCookieExpire()]);
      } else {
        qrStatus.value = message || "等待扫码结果…";
      }
    } catch (error) {
      if (qrVisible.value && qrKey.value === key) {
        qrStatus.value = error?.message || "网络波动，正在重试…";
      }
    } finally {
      pollingBusy = false;
    }
  }, 2000);
}

async function openQrLogin() {
  if (qrLoading.value) return;
  stopPolling();
  qrVisible.value = true;
  qrImage.value = "";
  qrKey.value = "";
  qrStatus.value = "正在生成二维码…";
  qrLoading.value = true;

  try {
    const res = await getNetmusicQrCode();
    if (res?.code !== 0 || !res.data?.image) {
      throw new Error(res?.message || "获取登录二维码失败");
    }
    if (!qrVisible.value) return;

    qrImage.value = res.data.image;
    qrKey.value = res.data.uniqueKey || "";
    if (!qrKey.value) {
      throw new Error("二维码缺少唯一标识，请重新获取");
    }
    qrStatus.value = "请使用网易云音乐 App 扫描二维码";
    startPolling(qrKey.value);
  } catch (error) {
    qrStatus.value = error?.message || "获取登录二维码失败";
    ElMessage.error(qrStatus.value);
  } finally {
    qrLoading.value = false;
  }
}

function resetForm() {
  form.MUSIC_A_T = "";
  form.MUSIC_U = "";
  form.MUSIC_R_T = "";
}

async function handleSubmit() {
  if (saving.value) return;
  if (
    !form.MUSIC_A_T.trim() ||
    !form.MUSIC_U.trim() ||
    !form.MUSIC_R_T.trim()
  ) {
    ElMessage.warning("请完整填写 MUSIC_A_T、MUSIC_U、MUSIC_R_T");
    return;
  }

  saving.value = true;
  try {
    const res = await setNetmusicCookie({
      MUSIC_A_T: form.MUSIC_A_T.trim(),
      MUSIC_U: form.MUSIC_U.trim(),
      MUSIC_R_T: form.MUSIC_R_T.trim(),
    });
    if (res?.data?.account != null) {
      ElMessage.success("设置成功，网易云账号已链接");
      resetForm();
      cookieExpireAt.value = 0;
      await Promise.all([loadStatus(), loadCookieExpire()]);
    } else {
      ElMessage.error(res?.message || "Cookie 无效，请检查后重试");
    }
  } catch (error) {
    ElMessage.error(error?.message || "设置 Cookie 失败");
  } finally {
    saving.value = false;
  }
}

onMounted(() => {
  startClock();
  loadStatus();
  loadCookieExpire();
});

onBeforeUnmount(() => {
  stopPolling();
  stopClock();
});
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="NETEASE CLOUD MUSIC"
      title="链接网易云"
      description="绑定网易云音乐账号，上传任务会通过该账号创建播客歌曲。此步骤为必填项。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="loadStatus">
          刷新状态
        </el-button>
      </template>
    </PageHeader>

    <div class="link-layout">
      <section v-loading="loading" class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>绑定状态</h3>
            <p>当前站点账号关联的网易云音乐账号</p>
          </div>
          <el-tag
            :type="profile ? 'success' : 'warning'"
            effect="light"
            round
          >
            {{ profile ? "已链接" : "未链接" }}
          </el-tag>
        </div>

        <div v-if="profile" class="profile-box">
          <MediaImage
            :src="profile.avatarUrl"
            :alt="profile.nickname"
            :width="88"
            :height="88"
            radius="50%"
          />
          <div class="profile-info">
            <strong>{{ profile.nickname || "网易云用户" }}</strong>
            <span v-if="profile.userId">UID · {{ profile.userId }}</span>
            <span>账号已链接，可正常接收上传任务。</span>
          </div>
        </div>

        <div v-else class="unlinked-box">
          <span class="unlinked-icon">
            <el-icon><Warning /></el-icon>
          </span>
          <div>
            <strong>尚未链接网易云音乐</strong>
            <p>
              可点击“扫码登录”使用网易云音乐 App 扫码，或在右侧粘贴 Cookie 完成绑定；未链接时，上传任务可能无法正常创建歌曲。
            </p>
          </div>
        </div>

        <div
          class="cookie-expire-bar"
          :class="{
            'is-expired': cookieExpireKnown && cookieRemainingMs <= 0,
          }"
        >
          <span class="cookie-expire-icon">
            <el-icon><Timer /></el-icon>
          </span>
          <div class="cookie-expire-main">
            <span class="cookie-expire-label">Cookie 过期时间</span>
            <strong class="cookie-expire-time">{{ cookieExpireText }}</strong>
            <span class="cookie-expire-remain">{{ cookieRemainingText }}</span>
          </div>
          <el-tag
            :type="cookieExpireTag.type"
            effect="light"
            round
          >
            {{ cookieExpireTag.label }}
          </el-tag>
        </div>

        <div class="status-actions">
          <el-button
            type="primary"
            :icon="Iphone"
            :loading="qrLoading"
            @click="openQrLogin"
          >
            扫码登录
          </el-button>
          <el-button
            :icon="RefreshRight"
            :loading="refreshingCookie"
            :disabled="!profile"
            @click="handleRefreshCookie"
          >
            刷新 Cookie
          </el-button>
          <el-button :icon="View" @click="tutorialVisible = true">
            如何获取 Cookie
          </el-button>
        </div>

        <div class="info-strip">
          <el-icon><Link /></el-icon>
          <p>
            扫码登录会定时检查扫码状态，二维码过期可在弹窗中重新获取；Cookie 仅用于当前站点账号调用网易云接口，请勿分享给他人。
          </p>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>手动粘贴 Cookie</h3>
            <p>填写以下三个字段后提交，提交成功会自动刷新绑定状态</p>
          </div>
        </div>

        <el-form label-position="top" @submit.prevent="handleSubmit">
          <el-form-item label="MUSIC_A_T">
            <el-input
              v-model="form.MUSIC_A_T"
              placeholder="请输入 MUSIC_A_T"
              autocomplete="off"
              clearable
            />
          </el-form-item>

          <el-form-item label="MUSIC_U">
            <el-input
              v-model="form.MUSIC_U"
              placeholder="请输入 MUSIC_U"
              autocomplete="off"
              clearable
            />
          </el-form-item>

          <el-form-item label="MUSIC_R_T">
            <el-input
              v-model="form.MUSIC_R_T"
              placeholder="请输入 MUSIC_R_T"
              autocomplete="off"
              clearable
            />
          </el-form-item>

          <div class="form-actions">
            <el-button @click="resetForm">重置</el-button>
            <el-button type="primary" native-type="submit" :loading="saving">
              保存并链接
            </el-button>
          </div>
        </el-form>
      </section>
    </div>

    <el-dialog
      v-model="qrVisible"
      title="扫码登录网易云音乐"
      width="min(420px, 92vw)"
      align-center
      append-to-body
      @closed="stopPolling"
    >
      <div class="qr-box">
        <div class="qr-frame">
          <MediaImage
            v-if="qrImage"
            :src="qrImage"
            alt="网易云音乐登录二维码"
            :width="248"
            :height="248"
            :radius="12"
            fit="contain"
          />
          <div v-else class="qr-loading">
            <el-icon class="is-loading"><Loading /></el-icon>
            <span>正在生成二维码…</span>
          </div>
        </div>
        <p class="qr-status">{{ qrStatus }}</p>
        <p class="qr-hint">
          打开网易云音乐 App，使用扫一扫功能扫描二维码，并在手机上确认登录。
        </p>
      </div>

      <template #footer>
        <div class="dialog-actions">
          <el-button @click="qrVisible = false">关闭</el-button>
          <el-button type="primary" :loading="qrLoading" @click="openQrLogin">
            重新获取二维码
          </el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="tutorialVisible"
      title="如何获取网易云 Cookie"
      width="min(900px, 94vw)"
      align-center
      append-to-body
    >
      <p class="tutorial-tip">
        前往 music.163.com 登录后按 F12，打开“应用（Application）→ Cookie”，复制
        MUSIC_A_T、MUSIC_U、MUSIC_R_T 三个值。
      </p>
      <img
        class="tutorial-image"
        src="/how.png"
        alt="网易云 Cookie 获取教程"
        loading="lazy"
      />
    </el-dialog>
  </div>
</template>

<style scoped>
.link-layout {
  display: grid;
  grid-template-columns: minmax(0, 0.95fr) minmax(0, 1.05fr);
  gap: 20px;
  align-items: start;
}

.profile-box {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px;
  border: 1px solid var(--border);
  border-radius: 16px;
  background: linear-gradient(135deg, #fff7fa, var(--surface-soft));
}

.profile-info {
  min-width: 0;
}

.profile-info strong,
.profile-info span {
  display: block;
}

.profile-info strong {
  font-size: 18px;
  font-weight: 700;
  word-break: break-word;
}

.profile-info span {
  margin-top: 5px;
  color: var(--text-secondary);
  font-size: 12.5px;
  line-height: 1.5;
}

.unlinked-box {
  display: flex;
  gap: 14px;
  padding: 18px;
  border: 1px solid #f5e4c8;
  border-radius: 16px;
  background: #fffaf2;
}

.unlinked-icon {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: #fff0d8;
  color: #d98a16;
  font-size: 20px;
}

.unlinked-box strong {
  display: block;
  font-size: 14px;
  font-weight: 650;
  color: #7a4e0b;
}

.unlinked-box p {
  margin-top: 5px;
  color: #98733e;
  font-size: 12.5px;
  line-height: 1.7;
}

.cookie-expire-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding: 14px 16px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--surface-soft);
}

.cookie-expire-bar.is-expired {
  border-color: #f3c3c3;
  background: #fff5f5;
}

.cookie-expire-icon {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: rgba(236, 65, 86, 0.1);
  color: var(--brand);
  font-size: 20px;
}

.cookie-expire-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.cookie-expire-label {
  color: var(--text-muted);
  font-size: 12px;
}

.cookie-expire-time {
  color: var(--text);
  font-size: 15px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  word-break: break-word;
}

.cookie-expire-remain {
  color: var(--text-secondary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.status-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 18px;
}

.info-strip {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--border);
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.65;
}

.info-strip .el-icon {
  flex-shrink: 0;
  margin-top: 3px;
}

.form-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 6px;
}

.qr-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 6px 0 4px;
}

.qr-frame {
  display: grid;
  place-items: center;
  width: 268px;
  height: 268px;
  border: 1px solid var(--border);
  border-radius: 16px;
  background: var(--surface-soft);
}

.qr-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  color: var(--text-muted);
  font-size: 12.5px;
}

.qr-loading .el-icon {
  color: var(--brand);
  font-size: 26px;
}

.qr-status {
  margin-top: 16px;
  color: var(--text);
  font-size: 13.5px;
  font-weight: 600;
  text-align: center;
}

.qr-hint {
  margin-top: 6px;
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.6;
  text-align: center;
}

.dialog-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.tutorial-tip {
  margin-bottom: 14px;
  color: var(--text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

.tutorial-image {
  display: block;
  width: 100%;
  border: 1px solid var(--border);
  border-radius: 12px;
}

@media (max-width: 900px) {
  .link-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 520px) {
  .profile-box {
    align-items: flex-start;
  }

  .qr-frame {
    width: 236px;
    height: 236px;
  }
}
</style>
