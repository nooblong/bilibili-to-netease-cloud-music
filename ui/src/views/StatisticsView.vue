<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  Bell,
  CopyDocument,
  Delete,
  Refresh,
  Ticket,
  TrendCharts,
  UploadFilled,
  User,
} from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  changePassword,
  changeUsername,
  deleteMyUser,
  generateOrder,
  getQueueInfo,
  getSysInfo,
  listMyUsers,
  refreshAll,
} from "@/api/system";
import { getBiliCurrentCookieInfo } from "@/api/bilibili";
import { getNetmusicLoginStatus } from "@/api/netmusic";
import { useAuthStore } from "@/stores/auth";
import { copyToClipboard } from "@/utils/download";
import { displayValue, replaceImageUrl } from "@/utils/format";

const auth = useAuthStore();
const router = useRouter();

const loading = ref(false);
const info = ref(null);
const netLogin = ref(false);
const biliInfo = ref(null);
const now = ref(Date.now());
let clockTimer = null;

const queue = ref([]);
const queueTotal = ref(0);
const queuePage = ref(1);
const queuePageSize = ref(10);
const queueLoading = ref(false);

const refreshing = ref(false);
const ordersLoading = ref(false);
const orderLoading = ref(false);
const deleting = ref(false);

const myUsers = ref([]);
const myUsersLoading = ref(false);
const myUsersLoaded = ref(false);

const orderDialog = reactive({
  visible: false,
  orderId: "",
  url: "",
  paidLoading: false,
});

const credentialDialog = reactive({
  visible: false,
  mode: "username",
  value: "",
  loading: false,
});

const isVip = computed(() => {
  const raw = info.value?.expireTime;
  if (!raw) return false;
  const timestamp = new Date(String(raw).replace(" ", "T")).getTime();
  return Number.isFinite(timestamp) && timestamp > Date.now();
});

const biliBound = computed(() => Boolean(info.value?.biliLogin));

function formatDateTime(timestamp) {
  const date = new Date(timestamp);
  const pad = (value) => String(value).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

const biliExpireKnown = computed(() => Number(biliInfo.value?.expireAt) > 0);
const biliExpireText = computed(() => {
  if (!biliExpireKnown.value) return "未知";
  return formatDateTime(Number(biliInfo.value.expireAt));
});
const biliExpireTag = computed(() => {
  if (!biliExpireKnown.value) return { type: "info", label: "未知" };
  const remaining = Number(biliInfo.value.expireAt) - now.value;
  if (remaining <= 0) return { type: "danger", label: "已过期" };
  if (remaining <= 3 * 24 * 60 * 60 * 1000) {
    return { type: "warning", label: "即将过期" };
  }
  return { type: "success", label: "有效" };
});
const biliVipText = computed(() => {
  if (!biliInfo.value?.vipKnown) return "大会员未知";
  if (biliInfo.value.isVip) {
    return biliInfo.value.vipLabel || "大会员";
  }
  return "非大会员";
});
const biliVipTagType = computed(() => {
  if (!biliInfo.value?.vipKnown) return "info";
  return biliInfo.value.isVip ? "warning" : "info";
});

// 已解锁每日限制时不再限制剩余上传次数，显示为无限符号
const remainingDisplay = computed(() =>
  isVip.value ? "∞" : displayValue(info.value?.remaining),
);

const statTiles = computed(() => [
  {
    label: "今日访问用户",
    value: info.value?.visitToday,
    icon: User,
    tone: "pink",
  },
  {
    label: "今日访问次数",
    value: info.value?.visitTodayTimes,
    icon: TrendCharts,
    tone: "blue",
  },
  {
    label: "今日上传成功",
    value: info.value?.todayUploadSuccessNum,
    sub: `今日共上传 ${displayValue(info.value?.todayUploadNum)} 次`,
    icon: UploadFilled,
    tone: "green",
  },
  {
    label: "活动中的订阅",
    value: info.value?.enabledSubscribeNum,
    sub: `${displayValue(info.value?.enabledSubscribeUserNum)} 位用户`,
    icon: Bell,
    tone: "amber",
  },
]);

const siteStats = computed(() => [
  { label: "已登录网易云用户数", value: info.value?.login163Num },
  { label: "今日访问用户数", value: info.value?.visitToday },
  { label: "今日总访问次数", value: info.value?.visitTodayTimes },
  { label: "今日总上传次数", value: info.value?.todayUploadNum },
  { label: "今日总上传成功次数", value: info.value?.todayUploadSuccessNum },
  { label: "总上传次数", value: info.value?.totalUploadNum },
  { label: "今日上传了的用户数", value: info.value?.todayUploadUserNum },
  {
    label: "今日检查到新视频的订阅数",
    value: info.value?.todayHasNewUploadSubscribe,
  },
  { label: "活动中的订阅数", value: info.value?.enabledSubscribeNum },
  { label: "有活动中订阅的用户数", value: info.value?.enabledSubscribeUserNum },
]);

const orders = computed(() =>
  Array.isArray(info.value?.myOrders) ? info.value.myOrders : [],
);

const credentialTitle = computed(() =>
  credentialDialog.mode === "username" ? "修改用户名" : "修改密码",
);

async function fetchOverview() {
  const [sysResult, netResult, biliResult] = await Promise.allSettled([
    getSysInfo(),
    getNetmusicLoginStatus(),
    getBiliCurrentCookieInfo(),
  ]);

  if (netResult.status === "fulfilled") {
    const res = netResult.value;
    netLogin.value = res?.code === 0 && res?.data?.profile != null;
  } else {
    netLogin.value = false;
  }

  if (biliResult.status === "fulfilled") {
    const res = biliResult.value;
    biliInfo.value = res?.code === 0 ? res.data || null : null;
  } else {
    biliInfo.value = null;
  }

  if (sysResult.status === "rejected") {
    throw sysResult.reason || new Error("获取账号信息失败");
  }

  const res = sysResult.value;
  if (res?.code !== 0) {
    throw new Error(res?.message || "获取账号信息失败");
  }
  info.value = res.data || null;
}

async function loadOverview(showSuccess = true) {
  loading.value = true;
  try {
    await fetchOverview();
    if (showSuccess) ElMessage.success("数据已更新");
  } catch (error) {
    ElMessage.error(error?.message || "获取账号信息失败");
  } finally {
    loading.value = false;
  }
}

async function loadQueue() {
  queueLoading.value = true;
  try {
    const res = await getQueueInfo({
      pageNo: queuePage.value,
      pageSize: queuePageSize.value,
    });
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载上传队列失败");
    }
    queue.value = res.data?.records || [];
    queueTotal.value = Number(res.data?.total || 0);
  } catch (error) {
    queue.value = [];
    queueTotal.value = 0;
    ElMessage.error(error?.message || "加载上传队列失败");
  } finally {
    queueLoading.value = false;
  }
}

watch([queuePage, queuePageSize], loadQueue);

function handleQueueSizeChange() {
  queuePage.value = 1;
}

async function handleOrdersRefresh() {
  ordersLoading.value = true;
  try {
    const res = await refreshAll();
    if (res?.code !== 0) {
      throw new Error(res?.message || "刷新订单失败");
    }
    await fetchOverview();
    ElMessage.success(res?.message || "订单信息已刷新");
  } catch (error) {
    ElMessage.error(error?.message || "刷新订单失败");
  } finally {
    ordersLoading.value = false;
  }
}

function buildOrderUrl(orderId) {
  const params = new URLSearchParams({
    plan_id: "742be7e6786d11f08f7152540025c377",
    remark: "你的留言",
    month: "1",
    custom_order_id: String(orderId),
  });
  return `https://ifdian.net/order/create?${params.toString()}`;
}

async function handleGenerateOrder() {
  if (!info.value?.login) {
    ElMessage.warning("请先登录账号");
    return;
  }
  if (orderLoading.value) return;

  orderLoading.value = true;
  try {
    const res = await generateOrder();
    if (res?.code !== 0 || res?.data == null) {
      throw new Error(res?.message || "生成订单失败");
    }
    orderDialog.orderId = String(res.data);
    orderDialog.url = buildOrderUrl(res.data);
    orderDialog.visible = true;
  } catch (error) {
    ElMessage.error(error?.message || "生成订单失败");
  } finally {
    orderLoading.value = false;
  }
}

function openOrderPage() {
  window.open(orderDialog.url, "_blank", "noopener");
}

async function copyText(text, message) {
  try {
    await copyToClipboard(text);
    ElMessage.success(message);
  } catch {
    ElMessage.warning("复制失败，请手动选择复制");
  }
}

async function confirmPaid() {
  orderDialog.paidLoading = true;
  try {
    const res = await refreshAll();
    if (res?.code !== 0) {
      throw new Error(res?.message || "刷新账号状态失败");
    }
    await fetchOverview();
    orderDialog.visible = false;
    ElMessage.success(res?.message || "已确认支付，账号状态已刷新");
  } catch (error) {
    ElMessage.error(error?.message || "刷新账号状态失败");
  } finally {
    orderDialog.paidLoading = false;
  }
}

function openCredentialDialog(mode) {
  credentialDialog.mode = mode;
  credentialDialog.value = mode === "username" ? auth.username : "";
  credentialDialog.visible = true;
}

async function submitCredential() {
  if (credentialDialog.loading) return;
  const isUsername = credentialDialog.mode === "username";
  const value = isUsername
    ? credentialDialog.value.trim()
    : credentialDialog.value;

  if (!value) {
    ElMessage.warning(isUsername ? "请输入新的用户名" : "请输入新的密码");
    return;
  }

  credentialDialog.loading = true;
  try {
    const res = isUsername
      ? await changeUsername({ username: value })
      : await changePassword({ password: value });
    if (res?.code !== 0) {
      throw new Error(res?.message || "修改失败");
    }
    ElMessage.success("修改成功，请重新登录");
    credentialDialog.visible = false;
    auth.logout();
    await router.replace({ name: "login" });
  } catch (error) {
    ElMessage.error(error?.message || "修改失败");
  } finally {
    credentialDialog.loading = false;
  }
}

async function handleDeleteAccount() {
  try {
    await ElMessageBox.confirm(
      "删除账号后无法恢复，且需要重新注册。已上传到网易云的内容不会被删除。",
      "永久删除此账号",
      {
        type: "warning",
        confirmButtonText: "永久删除",
        cancelButtonText: "取消",
        confirmButtonClass: "el-button--danger",
      },
    );
  } catch {
    return;
  }

  deleting.value = true;
  try {
    const res = await deleteMyUser();
    if (res?.code !== 0) {
      throw new Error(res?.message || "删除账号失败");
    }
    ElMessage.success("账号已删除");
    auth.logout();
    await router.replace({ name: "login" });
  } catch (error) {
    ElMessage.error(error?.message || "删除账号失败");
  } finally {
    deleting.value = false;
  }
}

async function handleLoadMyUsers() {
  myUsersLoading.value = true;
  try {
    const res = await listMyUsers();
    if (res?.code !== 0) {
      throw new Error(res?.message || "获取关联账号失败");
    }
    myUsers.value = Array.isArray(res.data) ? res.data : [];
    myUsersLoaded.value = true;
  } catch (error) {
    ElMessage.error(error?.message || "获取关联账号失败");
  } finally {
    myUsersLoading.value = false;
  }
}

onMounted(() => {
  now.value = Date.now();
  clockTimer = window.setInterval(() => {
    now.value = Date.now();
  }, 1000);
  loadOverview(false);
  loadQueue();
});

onBeforeUnmount(() => {
  if (clockTimer) {
    window.clearInterval(clockTimer);
    clockTimer = null;
  }
});
</script>

<template>
  <div v-loading="loading" class="page statistics-page">
    <PageHeader
      eyebrow="OVERVIEW"
      title="账号详情"
      description="查看网站运行数据、当前账号的登录与解锁状态，并管理上传队列。"
    >
      <template #actions>
      </template>
    </PageHeader>

    <section class="surface-card account-hero">
      <div class="hero-main">
        <div class="hero-avatar">{{ auth.initial }}</div>
        <div class="hero-copy">
          <div class="hero-title-row">
            <h2>{{ auth.username || "未登录用户" }}</h2>
            <el-tag
              :type="info?.login ? 'success' : 'danger'"
              effect="light"
              round
              size="small"
            >
              {{ info?.login ? "网页账号已登录" : "网页账号未登录" }}
            </el-tag>
            <el-tag
              :type="netLogin ? 'success' : 'warning'"
              effect="light"
              round
              size="small"
            >
              网易云{{ netLogin ? "已链接" : "未链接" }}
            </el-tag>
          </div>
          <p>
            {{
              isVip
                ? `每日限制已解锁，有效期至 ${info?.expireTime || "-"}`
                : "当前未解锁每日限制，解锁后可提升单曲与每日上传额度。"
            }}
          </p>
        </div>
      </div>

      <div class="hero-side">
        <div class="hero-quota">
          <span>今日剩余上传次数</span>
          <strong>{{ remainingDisplay }}</strong>
        </div>
      </div>
    </section>

    <section class="metric-grid">
      <div
        v-for="tile in statTiles"
        :key="tile.label"
        class="metric-card"
        :class="`tone-${tile.tone}`"
      >
        <span class="metric-icon">
          <el-icon><component :is="tile.icon" /></el-icon>
        </span>
        <div class="metric-copy">
          <span class="metric-label">{{ tile.label }}</span>
          <strong>{{ displayValue(tile.value) }}</strong>
          <small v-if="tile.sub">{{ tile.sub }}</small>
        </div>
      </div>
    </section>

    <div class="overview-grid">
      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>网站统计</h3>
            <p>全站访问、上传与订阅运行数据</p>
          </div>
          <el-tag effect="plain" round type="info">QQ 群 442092832</el-tag>
        </div>

        <div class="bili-state" :class="biliBound ? 'is-ok' : 'is-warn'">
          <div class="bili-avatar">
            <MediaImage
              v-if="biliInfo?.avatarUrl"
              :src="replaceImageUrl(biliInfo.avatarUrl)"
              :alt="biliInfo.nickname || 'B 站头像'"
              :width="46"
              :height="46"
              radius="50%"
            />
            <el-icon v-else><User /></el-icon>
          </div>
          <div class="bili-state-copy">
            <div class="bili-title-row">
              <strong>
                {{
                  biliInfo?.nickname ||
                  (biliBound ? "B 站账号登录" : "暂无可用 B 站登录")
                }}
              </strong>
              <el-tag
                :type="biliVipTagType"
                effect="light"
                round
                size="small"
              >
                {{ biliVipText }}
              </el-tag>
            </div>
            <div class="bili-meta-row">
              <span>
                Cookie 过期时间：
                <strong class="bili-expire-time">{{ biliExpireText }}</strong>
              </span>
              <el-tag
                :type="biliExpireTag.type"
                effect="light"
                round
                size="small"
              >
                {{ biliExpireTag.label }}
              </el-tag>
              <span v-if="biliInfo?.vipKnown && biliInfo.isVip && biliInfo.vipDueAt">
                大会员到期：{{ formatDateTime(Number(biliInfo.vipDueAt)) }}
              </span>
            </div>

          </div>
        </div>

        <div class="stats-list">
          <div v-for="row in siteStats" :key="row.label" class="stats-row">
            <span>{{ row.label }}</span>
            <strong>{{ displayValue(row.value) }}</strong>
          </div>
        </div>

        <div class="feedback-line">
          遇到问题？
          <a
            href="https://github.com/nooblong/bilibili-to-netease-cloud-music/issues"
            target="_blank"
            rel="noopener noreferrer"
          >
            提交到 GitHub Issue
          </a>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>账号与解锁</h3>
            <p>当前登录、网易云绑定与会员权益</p>
          </div>
          <el-tag :type="isVip ? 'success' : 'info'" effect="light" round>
            {{ isVip ? "已解锁" : "未解锁" }}
          </el-tag>
        </div>

        <div class="fact-list">
          <div class="fact-row">
            <span>网站账号</span>
            <strong :class="info?.login ? 'text-success' : 'text-danger'">
              {{ info?.login ? "已登录" : "未登录" }}
            </strong>
          </div>
          <div class="fact-row">
            <span>网易云音乐</span>
            <strong :class="netLogin ? 'text-success' : 'text-danger'">
              {{ netLogin ? "已登录" : "未登录" }}
            </strong>
          </div>
          <div class="fact-row">
            <span>是否解锁</span>
            <strong>{{ isVip ? "是" : "否" }}</strong>
          </div>
          <div class="fact-row">
            <span>解锁有效时间</span>
            <strong>{{ isVip ? info?.expireTime || "-" : "-" }}</strong>
          </div>
          <div class="fact-row">
            <span>今日剩余上传次数</span>
            <strong>{{ remainingDisplay }}</strong>
          </div>
          <div class="fact-row">
            <span>爱发电用户 ID</span>
            <strong>{{ displayValue(info?.afdId) }}</strong>
          </div>
        </div>

        <div class="perk-box">
          <span class="perk-title">解锁每日限制 · ¥5 / 月</span>
          <ul>
            <li>解除单曲 2 小时上传限制</li>
            <li>解除每天 100 首上传限制</li>
          </ul>
          <el-button
            type="primary"
            :icon="Ticket"
            :loading="orderLoading"
            :disabled="!info?.login"
            @click="handleGenerateOrder"
          >
            {{ isVip ? "续费每日限制" : "立即解锁" }}
          </el-button>
        </div>

        <p class="binding-hint">
          还没绑定网易云？
          <router-link :to="{ name: 'netease-link' }">
            前往链接网易云 →
          </router-link>
        </p>
      </section>
    </div>

    <section class="surface-card card-pad">
      <div class="card-head">
        <div>
          <h3>我的发电订单</h3>
          <p>用于解锁每日上传限制的订单记录</p>
        </div>
        <el-button
          text
          :icon="Refresh"
          :loading="ordersLoading"
          :disabled="!info?.login"
          @click="handleOrdersRefresh"
        >
          手动刷新
        </el-button>
      </div>

      <div v-if="orders.length" class="order-list">
        <div
          v-for="order in orders"
          :key="order.id ?? order.orderId"
          class="order-item"
        >
          <div class="order-main">
            <span class="order-id">订单号：{{ order.orderId }}</span>
            <span class="order-time">{{ order.createTime || "-" }}</span>
          </div>
          <strong class="order-amount">¥{{ order.showAmount ?? "-" }}</strong>
        </div>
      </div>
      <div v-else class="empty-line">暂无发电订单</div>
    </section>

    <section class="surface-card card-pad">
      <div class="card-head">
        <div>
          <h3>账号管理</h3>
          <p>检查同网易云关联账号、修改登录凭据或注销当前账号</p>
        </div>
      </div>

      <div class="manage-grid">
        <div class="manage-block">
          <div class="manage-block__head">
            <div>
              <h4>关联账号</h4>
              <p>同一个网易云账号下注册的其他站点账号</p>
            </div>
            <el-button
              size="small"
              :loading="myUsersLoading"
              @click="handleLoadMyUsers"
            >
              查看关联账号
            </el-button>
          </div>

          <div v-if="myUsers.length" class="user-list">
            <div
              v-for="user in myUsers"
              :key="user.id ?? user.username"
              class="user-row"
            >
              <span class="mini-avatar">
                {{ (user.username || "U").slice(0, 1).toUpperCase() }}
              </span>
              <span class="user-row__name">{{ user.username }}</span>
              <el-tag
                v-if="user.username === auth.username"
                size="small"
                type="success"
                effect="light"
                round
              >
                当前账号
              </el-tag>
            </div>
          </div>
          <p v-else-if="myUsersLoaded" class="manage-tip">暂无关联账号</p>
          <p v-else class="manage-tip">
            不要注册多个绑定同一网易云账号的站点账号。
          </p>
        </div>

        <div class="manage-block">
          <div class="manage-block__head">
            <div>
              <h4>登录凭据</h4>
              <p>修改成功后会自动退出登录</p>
            </div>
          </div>
          <div class="manage-actions">
            <el-button :disabled="!info?.login" @click="openCredentialDialog('username')">
              修改用户名
            </el-button>
            <el-button :disabled="!info?.login" @click="openCredentialDialog('password')">
              修改密码
            </el-button>
          </div>
          <p class="manage-tip">当前用户名：{{ auth.username || "-" }}</p>
        </div>

        <div class="manage-block danger-block">
          <div class="manage-block__head">
            <div>
              <h4>永久删除账号</h4>
              <p>删除账号（不包含已上传到网易云的内容），此操作不可恢复。</p>
            </div>
          </div>
          <div class="manage-actions">
            <el-button
              type="danger"
              plain
              :icon="Delete"
              :loading="deleting"
              :disabled="!info?.login"
              @click="handleDeleteAccount"
            >
              永久删除此账号
            </el-button>
          </div>
        </div>
      </div>
    </section>

    <section class="surface-card table-card">
      <div class="table-card__head">
        <div>
          <h3>上传队列</h3>
          <p>等待上传或处理中的任务，共 {{ queueTotal }} 条</p>
        </div>
        <el-button text :icon="Refresh" :loading="queueLoading" @click="loadQueue">
          刷新队列
        </el-button>
      </div>

      <div class="table-card__body">
        <el-table
          v-loading="queueLoading"
          :data="queue"
          row-key="id"
          empty-text="当前没有排队中的上传任务"
        >
          <el-table-column prop="id" label="ID" width="100" />
          <el-table-column label="合并名称" min-width="280">
            <template #default="{ row }">
              <span class="cell-strong">{{ row.mergeTitle || "-" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="优先级" width="120">
            <template #default="{ row }">
              <el-tag type="info" effect="plain" round size="small">
                {{ displayValue(row.priority) }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-if="queueTotal > 0" class="pagination-bar">
        <el-pagination
          v-model:current-page="queuePage"
          v-model:page-size="queuePageSize"
          :page-sizes="[10, 20, 50]"
          :total="queueTotal"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="handleQueueSizeChange"
        />
      </div>
    </section>

    <el-dialog
      v-model="orderDialog.visible"
      title="解锁每日限制"
      width="min(580px, 92vw)"
      align-center
      append-to-body
    >
      <div class="order-dialog">
        <div class="order-summary">
          <div>
            <span>解锁方案</span>
            <strong>解除单曲与每日上传限制</strong>
          </div>
          <div class="order-price"><small>¥</small>5<em>/ 月</em></div>
        </div>

        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="请不要修改订单链接"
          description="打开爱发电页面完成支付，然后回到这里点击“我已完成支付”以刷新账号状态。"
        />

        <div class="order-field">
          <label>订单号</label>
          <div class="copy-row">
            <el-input :model-value="orderDialog.orderId" readonly />
            <el-button
              :icon="CopyDocument"
              @click="copyText(orderDialog.orderId, '订单号已复制')"
            >
              复制
            </el-button>
          </div>
        </div>

        <div class="order-field">
          <label>支付链接</label>
          <div class="copy-row">
            <el-input :model-value="orderDialog.url" readonly />
            <el-button
              :icon="CopyDocument"
              @click="copyText(orderDialog.url, '支付链接已复制')"
            >
              复制
            </el-button>
          </div>
        </div>
      </div>

      <template #footer>
        <div class="dialog-actions">
          <el-button @click="orderDialog.visible = false">取消</el-button>
          <el-button
            type="primary"
            plain
            :loading="orderDialog.paidLoading"
            @click="confirmPaid"
          >
            我已完成支付
          </el-button>
          <el-button type="primary" @click="openOrderPage">
            前往支付页面
          </el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="credentialDialog.visible"
      :title="credentialTitle"
      width="min(460px, 92vw)"
      align-center
      append-to-body
    >
      <el-form label-position="top" @submit.prevent="submitCredential">
        <el-form-item :label="credentialDialog.mode === 'username' ? '新用户名' : '新密码'">
          <el-input
            v-model="credentialDialog.value"
            :type="credentialDialog.mode === 'password' ? 'password' : 'text'"
            :placeholder="credentialDialog.mode === 'username' ? '输入新用户名' : '输入新密码'"
            :show-password="credentialDialog.mode === 'password'"
            maxlength="50"
            clearable
            @keyup.enter="submitCredential"
          />
        </el-form-item>
      </el-form>
      <p class="dialog-hint">修改成功后会自动退出登录，请使用新凭据重新登录。</p>

      <template #footer>
        <div class="dialog-actions">
          <el-button @click="credentialDialog.visible = false">取消</el-button>
          <el-button
            type="primary"
            :loading="credentialDialog.loading"
            @click="submitCredential"
          >
            确认修改
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.statistics-page {
  position: relative;
}

.account-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 22px;
  flex-wrap: wrap;
  padding: 24px 26px;
  background:
    radial-gradient(520px 240px at 100% 0%, rgba(244, 91, 134, 0.11), transparent 65%),
    #fff;
}

.hero-main {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
}

.hero-avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 58px;
  height: 58px;
  border-radius: 18px;
  color: #fff;
  font-size: 24px;
  font-weight: 750;
  background: linear-gradient(135deg, #fb7299, #ff9466);
  box-shadow: 0 12px 24px rgba(244, 91, 134, 0.26);
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.hero-title-row h2 {
  margin-right: 2px;
  font-size: 20px;
  font-weight: 720;
  word-break: break-all;
}

.hero-copy p {
  margin-top: 7px;
  color: var(--text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.hero-side {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.hero-quota {
  display: flex;
  flex-direction: column;
  padding-right: 18px;
}

.hero-quota span {
  color: var(--text-muted);
  font-size: 12px;
}

.hero-quota strong {
  margin-top: 2px;
  color: var(--text);
  font-size: 26px;
  font-weight: 750;
  line-height: 1.15;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.metric-card {
  display: flex;
  gap: 14px;
  min-width: 0;
  padding: 18px 20px;
  border: 1px solid var(--border);
  border-radius: 16px;
  background: #fff;
  box-shadow: var(--shadow-sm);
}

.metric-icon {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  border-radius: 13px;
  font-size: 20px;
}

.tone-pink .metric-icon {
  color: #e64c7c;
  background: #fff0f5;
}

.tone-blue .metric-icon {
  color: #4d7fe6;
  background: #edf4ff;
}

.tone-green .metric-icon {
  color: #129a68;
  background: #e9f8f2;
}

.tone-amber .metric-icon {
  color: #d98a16;
  background: #fff6e8;
}

.metric-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.metric-label {
  color: var(--text-secondary);
  font-size: 12.5px;
}

.metric-copy strong {
  color: var(--text);
  font-size: 26px;
  font-weight: 750;
  line-height: 1.25;
}

.metric-copy small {
  overflow: hidden;
  color: var(--text-muted);
  font-size: 11.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.overview-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
  align-items: start;
}

.bili-state {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 14px;
  padding: 13px 14px;
  border-radius: 12px;
}

.bili-state.is-ok {
  color: #0e7a53;
  background: var(--success-soft);
}

.bili-state.is-warn {
  color: #94600f;
  background: var(--warning-soft);
}

.bili-avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 46px;
  height: 46px;
  overflow: hidden;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.65);
  font-size: 20px;
}

.bili-state-copy {
  flex: 1;
  min-width: 0;
}

.bili-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.bili-title-row strong {
  color: inherit;
  font-size: 13.5px;
  font-weight: 650;
}

.bili-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 12px;
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  opacity: 0.9;
}

.bili-expire-time {
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.bili-state p {
  margin-top: 5px;
  font-size: 12px;
  line-height: 1.6;
  opacity: 0.85;
}

.stats-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 24px;
}

.stats-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px dashed #edf0f6;
  font-size: 13px;
}

.stats-row span {
  color: var(--text-secondary);
}

.stats-row strong {
  color: var(--text);
  font-weight: 650;
}

.feedback-line {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--border);
  color: var(--text-muted);
  font-size: 12.5px;
}

.feedback-line a {
  font-weight: 600;
}

.fact-list {
  display: flex;
  flex-direction: column;
}

.fact-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px dashed #edf0f6;
  font-size: 13px;
}

.fact-row span {
  flex-shrink: 0;
  color: var(--text-secondary);
}

.fact-row strong {
  font-weight: 650;
  text-align: right;
  word-break: break-word;
}

.perk-box {
  margin-top: 16px;
  padding: 16px;
  border: 1px solid #fde0e9;
  border-radius: 14px;
  background: linear-gradient(135deg, #fff7fa, #fff);
}

.perk-title {
  color: var(--text);
  font-size: 13.5px;
  font-weight: 680;
}

.perk-box ul {
  margin: 10px 0 14px;
  padding-left: 18px;
  color: var(--text-secondary);
  font-size: 12.5px;
  line-height: 1.9;
}

.binding-hint {
  margin-top: 14px;
  color: var(--text-muted);
  font-size: 12.5px;
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.order-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 16px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--surface-soft);
}

.order-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.order-id {
  font-size: 13px;
  font-weight: 600;
  word-break: break-all;
}

.order-time {
  color: var(--text-muted);
  font-size: 12px;
}

.order-amount {
  color: var(--brand-strong);
  font-size: 17px;
  white-space: nowrap;
}

.empty-line {
  padding: 22px;
  border-radius: 12px;
  background: var(--surface-soft);
  color: var(--text-muted);
  font-size: 13px;
  text-align: center;
}

.manage-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.manage-block {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 18px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--surface-soft);
}

.manage-block__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.manage-block h4 {
  font-size: 14px;
  font-weight: 650;
}

.manage-block p {
  margin-top: 5px;
  color: var(--text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.manage-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.manage-tip {
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.6;
}

.danger-block {
  border-color: #fbe3e5;
  background: #fff8f8;
}

.user-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.user-row {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: #fff;
}

.mini-avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  color: #d9436e;
  font-size: 12px;
  font-weight: 700;
  background: #ffeef3;
}

.user-row__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.order-dialog {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.order-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--surface-soft);
}

.order-summary span {
  display: block;
  color: var(--text-muted);
  font-size: 12px;
}

.order-summary strong {
  display: block;
  margin-top: 4px;
  font-size: 15px;
}

.order-price {
  color: var(--brand-strong);
  font-size: 30px;
  font-weight: 750;
  line-height: 1;
  white-space: nowrap;
}

.order-price small {
  margin-right: 2px;
  font-size: 15px;
}

.order-price em {
  margin-left: 3px;
  color: var(--text-muted);
  font-size: 12px;
  font-style: normal;
  font-weight: 500;
}

.order-field label {
  display: block;
  margin-bottom: 6px;
  color: var(--text-secondary);
  font-size: 12.5px;
  font-weight: 600;
}

.copy-row {
  display: flex;
  gap: 8px;
}

.copy-row :deep(.el-input) {
  flex: 1;
  min-width: 0;
}

.dialog-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.dialog-hint {
  margin-top: 4px;
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.6;
}

@media (max-width: 1200px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .manage-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 920px) {
  .overview-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .account-hero {
    padding: 18px 16px;
  }

  .hero-side {
    width: 100%;
    justify-content: space-between;
  }

  .hero-quota {
    padding-right: 0;
    border-right: none;
  }

  .metric-grid {
    grid-template-columns: 1fr;
  }

  .stats-list {
    grid-template-columns: 1fr;
  }
}
</style>
