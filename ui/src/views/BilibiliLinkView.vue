<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  Iphone,
  Link,
  Loading,
  Refresh,
  View,
  Warning,
} from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  checkBiliQr,
  getBiliQrCode,
  getBiliSelfInfo,
  setBiliCookies,
} from "@/api/bilibili";
import { replaceImageUrl } from "@/utils/format";

const loading = ref(false);
const saving = ref(false);
const userInfo = ref(null);
const tutorialVisible = ref(false);

const form = reactive({
  sessdata: "",
  bili_jct: "",
  ac_time_value: "",
});

const qrVisible = ref(false);
const qrImage = ref("");
const qrKey = ref("");
const qrStatus = ref("");
const qrLoading = ref(false);

let pollTimer = null;
let pollingBusy = false;

async function loadStatus() {
  loading.value = true;
  try {
    const res = await getBiliSelfInfo();
    if (res?.code === 0) {
      userInfo.value = res.data?.data ?? null;
    } else {
      userInfo.value = null;
      ElMessage.error(res?.message || "获取 B 站登录状态失败");
    }
  } catch (error) {
    userInfo.value = null;
    ElMessage.error(error?.message || "获取 B 站登录状态失败");
  } finally {
    loading.value = false;
  }
}

function resetForm() {
  form.sessdata = "";
  form.bili_jct = "";
  form.ac_time_value = "";
}

async function handleSubmit() {
  if (saving.value) return;
  if (!form.sessdata.trim() || !form.bili_jct.trim()) {
    ElMessage.warning("请填写 sessdata 与 bili_jct");
    return;
  }

  saving.value = true;
  try {
    const res = await setBiliCookies({
      sessdata: form.sessdata.trim(),
      bili_jct: form.bili_jct.trim(),
      ac_time_value: form.ac_time_value.trim(),
    });
    if (res?.data?.account != null) {
      ElMessage.success("设置成功，B 站账号已链接");
      resetForm();
      await loadStatus();
    } else {
      ElMessage.error(res?.message || "Cookie 无效，请检查后重试");
    }
  } catch (error) {
    ElMessage.error(error?.message || "设置 Cookie 失败");
  } finally {
    saving.value = false;
  }
}

function stopPolling() {
  if (pollTimer) {
    window.clearInterval(pollTimer);
    pollTimer = null;
  }
}

function startPolling(key) {
  stopPolling();
  pollTimer = window.setInterval(async () => {
    if (pollingBusy || !key) return;
    pollingBusy = true;
    try {
      const res = await checkBiliQr({ key, timestamp: Date.now() });
      const payload = res?.data?.data;
      const code = payload?.code;
      const message = payload?.message || res?.message || "";

      if (typeof code !== "number") {
        qrStatus.value = message || "等待扫码结果…";
        return;
      }

      if (code === 86038) {
        qrStatus.value = message || "二维码已过期，请重新获取";
        stopPolling();
      } else if (code === 86101) {
        qrStatus.value = message || "等待扫码…";
      } else if (code === 86090) {
        qrStatus.value = message || "已扫码，请在手机上确认登录";
      } else {
        stopPolling();
        qrStatus.value = "登录成功，正在同步账号信息…";
        ElMessage.success(message || "B 站账号登录成功");
        qrVisible.value = false;
        await loadStatus();
      }
    } catch {
      qrStatus.value = "网络波动，正在重试…";
    } finally {
      pollingBusy = false;
    }
  }, 3000);
}

async function openQrLogin() {
  if (qrLoading.value) return;
  stopPolling();
  pollingBusy = false;

  qrVisible.value = true;
  qrImage.value = "";
  qrKey.value = "";
  qrStatus.value = "正在生成二维码…";
  qrLoading.value = true;

  try {
    const res = await getBiliQrCode();
    if (res?.code !== 0 || !res.data?.image) {
      throw new Error(res?.message || "获取登录二维码失败");
    }
    if (!qrVisible.value) return;

    qrImage.value = res.data.image;
    qrKey.value = res.data.uniqueKey || "";
    if (!qrKey.value) {
      throw new Error("二维码缺少唯一标识，请重新获取");
    }
    qrStatus.value = "请使用 B 站手机客户端扫码登录";
    startPolling(qrKey.value);
  } catch (error) {
    qrStatus.value = error?.message || "获取登录二维码失败";
    ElMessage.error(qrStatus.value);
  } finally {
    qrLoading.value = false;
  }
}

onMounted(loadStatus);

onBeforeUnmount(stopPolling);
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="BILIBILI ACCOUNT"
      title="链接 B 站"
      description="绑定 B 站账号用于解析视频、合集与收藏夹。未绑定时会停止检查订阅和上传，建议完成绑定。"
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
            <p>当前站点账号关联的 B 站账号</p>
          </div>
          <el-tag
            :type="userInfo ? 'success' : 'warning'"
            effect="light"
            round
          >
            {{ userInfo ? "已链接" : "未链接" }}
          </el-tag>
        </div>

        <div v-if="userInfo" class="profile-box">
          <MediaImage
            :src="replaceImageUrl(userInfo.face)"
            :alt="userInfo.name"
            :width="88"
            :height="88"
            radius="50%"
          />
          <div class="profile-info">
            <strong>{{ userInfo.name || "B 站用户" }}</strong>
            <span v-if="userInfo.mid">UID · {{ userInfo.mid }}</span>
            <span>B 站账号已链接，解析与订阅检查可正常调用 B 站接口。</span>
          </div>
        </div>

        <div v-else class="unlinked-box">
          <span class="unlinked-icon">
            <el-icon><Warning /></el-icon>
          </span>
          <div>
            <strong>尚未链接 B 站账号</strong>
            <p>
              没有可用的 B 站登录时会停止检查订阅和上传，可自行登录一个，或联系群主处理。
            </p>
          </div>
        </div>

        <div class="status-actions">
          <el-button type="primary" :icon="Iphone" @click="openQrLogin">
            扫码登录
          </el-button>
          <el-button :icon="View" @click="tutorialVisible = true">
            如何获取 Cookie
          </el-button>
        </div>

        <div class="info-strip">
          <el-icon><Link /></el-icon>
          <p>
            扫码登录会定时检查扫码状态；若二维码过期，可在弹窗中重新获取。也可以直接粘贴 Cookie。
          </p>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>手动粘贴 Cookie</h3>
            <p>填写以下字段后提交，提交成功会自动刷新绑定状态</p>
          </div>
        </div>

        <el-form label-position="top" @submit.prevent="handleSubmit">
          <el-form-item label="sessdata">
            <el-input
              v-model="form.sessdata"
              placeholder="请输入 sessdata"
              autocomplete="off"
              clearable
            />
          </el-form-item>

          <el-form-item label="bili_jct">
            <el-input
              v-model="form.bili_jct"
              placeholder="请输入 bili_jct"
              autocomplete="off"
              clearable
            />
          </el-form-item>

          <el-form-item label="ac_time_value（可不填）">
            <el-input
              v-model="form.ac_time_value"
              placeholder="请输入 ac_time_value"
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
      title="扫码登录 B 站"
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
            alt="B 站登录二维码"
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
          打开 B 站手机客户端，使用扫一扫功能扫码并确认登录。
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
      title="如何获取 B 站 Cookie"
      width="min(900px, 94vw)"
      align-center
      append-to-body
    >
      <p class="tutorial-tip">
        登录 bilibili.com 后按 F12 打开开发者工具，在“应用（Application）→
        Cookie”中复制 sessdata 与 bili_jct，ac_time_value 可按需填写。
      </p>
      <img
        class="tutorial-image"
        src="/how2.png"
        alt="B 站 Cookie 获取教程"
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
  background: linear-gradient(135deg, #f2f8ff, var(--surface-soft));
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
  color: #7a4e0b;
  font-size: 14px;
  font-weight: 650;
}

.unlinked-box p {
  margin-top: 5px;
  color: #98733e;
  font-size: 12.5px;
  line-height: 1.7;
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
