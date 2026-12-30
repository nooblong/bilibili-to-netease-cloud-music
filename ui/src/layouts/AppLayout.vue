<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowRight,
  Expand,
  Fold,
  Menu,
  SwitchButton,
} from "@element-plus/icons-vue";
import AppSidebar from "@/components/AppSidebar.vue";
import { recordVisit } from "@/api/system";
import { useAuthStore } from "@/stores/auth";

const COLLAPSED_KEY = "sidebarCollapsed";
const VISIT_RECORDED_KEY = "btncm_visit_recorded";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const collapsed = ref(localStorage.getItem(COLLAPSED_KEY) === "1");
const isMobile = ref(false);
const mobileOpen = ref(false);

const currentTitle = computed(() => route.meta.title || "账号详情");

function updateViewport() {
  isMobile.value = window.innerWidth < 992;
  if (!isMobile.value) mobileOpen.value = false;
}

function toggleSidebar() {
  if (isMobile.value) {
    mobileOpen.value = true;
  } else {
    collapsed.value = !collapsed.value;
  }
}

watch(collapsed, (value) => {
  localStorage.setItem(COLLAPSED_KEY, value ? "1" : "0");
});

watch(
  () => route.fullPath,
  () => {
    mobileOpen.value = false;
  },
);

// 打开页面到关闭页面算一次访问；sessionStorage 在关闭页面后自动清空
function recordVisitOnce() {
  if (!auth.isAuthenticated) return;
  if (sessionStorage.getItem(VISIT_RECORDED_KEY) === "1") return;
  sessionStorage.setItem(VISIT_RECORDED_KEY, "1");
  recordVisit().catch(() => {
    sessionStorage.removeItem(VISIT_RECORDED_KEY);
  });
}

onMounted(() => {
  recordVisitOnce();
  updateViewport();
  window.addEventListener("resize", updateViewport);
});

onBeforeUnmount(() => {
  window.removeEventListener("resize", updateViewport);
});

async function handleLogout() {
  try {
    await ElMessageBox.confirm(
      "退出后需要重新登录，才能继续管理播客与订阅。",
      "退出登录",
      {
        type: "warning",
        confirmButtonText: "退出登录",
        cancelButtonText: "取消",
      },
    );
  } catch {
    return;
  }
  auth.logout();
  ElMessage.success("已退出登录");
  router.replace({ name: "login" });
}
</script>

<template>
  <div class="app-shell" :class="{ 'is-collapsed': collapsed && !isMobile }">
    <div v-if="!isMobile" class="app-aside">
      <AppSidebar :collapsed="collapsed" />
    </div>

    <el-drawer
      v-model="mobileOpen"
      direction="ltr"
      size="268px"
      :with-header="false"
      class="mobile-nav-drawer"
      append-to-body
    >
      <AppSidebar @navigate="mobileOpen = false" />
    </el-drawer>

    <div class="app-main">
      <header class="app-header">
        <div class="header-left">
          <el-button
            class="icon-btn"
            circle
            text
            :aria-label="isMobile ? '打开导航' : '切换侧边栏'"
            @click="toggleSidebar"
          >
            <el-icon :size="19">
              <Menu v-if="isMobile" />
              <Expand v-else-if="collapsed" />
              <Fold v-else />
            </el-icon>
          </el-button>
          <div class="header-crumb">
            <span>工作台</span>
            <el-icon><ArrowRight /></el-icon>
            <strong>{{ currentTitle }}</strong>
          </div>
        </div>

        <div class="header-right">
          <template v-if="auth.isAuthenticated">
            <div class="user-chip">
              <span class="user-avatar">{{ auth.initial }}</span>
              <div class="user-meta">
                <strong>{{ auth.username || "已登录用户" }}</strong>
                <span>btncm 用户</span>
              </div>
            </div>
            <el-button class="logout-btn" text @click="handleLogout">
              <el-icon><SwitchButton /></el-icon>
              <span class="hide-sm">退出</span>
            </el-button>
          </template>
          <el-button
            v-else
            type="primary"
            round
            @click="router.push({ name: 'login' })"
          >
            登录
          </el-button>
        </div>
      </header>

      <main class="app-content">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>
