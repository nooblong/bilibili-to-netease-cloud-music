import { createRouter, createWebHistory } from "vue-router";
import pinia from "@/stores";
import { useAuthStore } from "@/stores/auth";

const AppLayout = () => import("@/layouts/AppLayout.vue");

const routes = [
  {
    path: "/login",
    name: "login",
    component: () => import("@/views/auth/LoginView.vue"),
    meta: { title: "登录", guestOnly: true },
  },
  {
    path: "/register",
    name: "register",
    component: () => import("@/views/auth/RegisterView.vue"),
    meta: { title: "注册", guestOnly: true },
  },
  {
    path: "/forgot-password",
    redirect: { name: "login" },
  },
  {
    path: "/",
    component: AppLayout,
    children: [
      {
        path: "",
        redirect: { name: "statistics" },
      },
      {
        path: "statistics",
        name: "statistics",
        component: () => import("@/views/StatisticsView.vue"),
        meta: { title: "账号详情", requiresAuth: true },
      },
      {
        path: "voicelist",
        name: "voicelist",
        component: () => import("@/views/VoicelistView.vue"),
        meta: { title: "我的播客", requiresAuth: true },
      },
      {
        path: "upload",
        name: "upload",
        component: () => import("@/views/UploadListView.vue"),
        meta: { title: "上传列表", requiresAuth: true },
      },
      {
        path: "upload/create",
        name: "upload-create",
        component: () => import("@/views/UploadCreateView.vue"),
        meta: { title: "单曲上传", activeMenu: "/upload", requiresAuth: true },
      },
      {
        path: "subscribe",
        name: "subscribe",
        component: () => import("@/views/SubscribeListView.vue"),
        meta: { title: "订阅列表", requiresAuth: true },
      },
      {
        path: "subscribe/create",
        name: "subscribe-create",
        component: () => import("@/views/SubscribeCreateView.vue"),
        meta: { title: "创建订阅", activeMenu: "/subscribe", requiresAuth: true },
      },
      {
        path: "subscribe/:id/edit",
        name: "subscribe-edit",
        component: () => import("@/views/SubscribeEditView.vue"),
        meta: { title: "编辑订阅", activeMenu: "/subscribe", requiresAuth: true },
      },
      {
        path: "loginNetease",
        name: "netease-link",
        component: () => import("@/views/NeteaseLinkView.vue"),
        meta: { title: "链接网易云", requiresAuth: true },
      },
      {
        path: "loginBili",
        name: "bilibili-link",
        component: () => import("@/views/BilibiliLinkView.vue"),
        meta: { title: "链接 B 站", requiresAuth: true },
      },
      {
        path: "azi",
        name: "azi",
        component: () => import("@/views/AziView.vue"),
        meta: { title: "下载审核未通过", requiresAuth: true },
      },
      {
        path: "download",
        name: "download",
        component: () => import("@/views/DownloadView.vue"),
        meta: { title: "下载 B 站音视频", requiresAuth: true },
      },
      {
        path: "emoji",
        name: "emoji",
        component: () => import("@/views/EmojiView.vue"),
        meta: { title: "表情包大全" },
      },
    ],
  },
  // 兼容旧版 React 路由地址
  {
    path: "/voicelistList",
    redirect: (to) => ({ name: "voicelist", query: to.query }),
  },
  {
    path: "/uploadList",
    redirect: (to) => ({ name: "upload", query: to.query }),
  },
  {
    path: "/uploadList/create",
    redirect: (to) => ({ name: "upload-create", query: to.query }),
  },
  {
    path: "/subscribeList",
    redirect: (to) => ({ name: "subscribe", query: to.query }),
  },
  {
    path: "/subscribeList/create",
    redirect: (to) => ({ name: "subscribe-create", query: to.query }),
  },
  {
    path: "/subscribeList/edit/:id",
    redirect: (to) => ({ name: "subscribe-edit", params: { id: to.params.id } }),
  },
  {
    path: "/:pathMatch(.*)*",
    redirect: { name: "statistics" },
  },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    return savedPosition || { top: 0 };
  },
});

router.beforeEach((to) => {
  const auth = useAuthStore(pinia);

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return {
      name: "login",
      query: to.fullPath && to.fullPath !== "/" ? { redirect: to.fullPath } : {},
    };
  }

  if (to.meta.guestOnly && auth.isAuthenticated) {
    return { name: "statistics" };
  }

  return true;
});

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · BiliPod` : "BiliPod · 播客管理台";
});

export default router;
