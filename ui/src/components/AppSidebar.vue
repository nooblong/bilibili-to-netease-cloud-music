<script setup>
import { computed } from "vue";
import { useRoute } from "vue-router";
import {
  Bell,
  DataAnalysis,
  Download,
  Headset,
  Microphone,
  PictureFilled,
  UploadFilled,
  VideoCamera,
  Warning,
} from "@element-plus/icons-vue";
import { useAuthStore } from "@/stores/auth";

defineProps({
  collapsed: { type: Boolean, default: false },
});

const emit = defineEmits(["navigate"]);

const route = useRoute();
const auth = useAuthStore();

const sections = computed(() => {
  if (!auth.isAuthenticated) {
    return [
      {
        title: "公开浏览",
        items: [{ path: "/emoji", label: "表情包大全", icon: PictureFilled }],
      },
    ];
  }

  return [
    {
      title: "内容管理",
      items: [
        { path: "/voicelist", label: "我的播客", icon: Microphone },
        { path: "/upload", label: "上传列表", icon: UploadFilled },
        { path: "/subscribe", label: "订阅列表", icon: Bell },
      ],
    },
    {
      title: "账号与授权",
      items: [
        { path: "/statistics", label: "账号详情", icon: DataAnalysis },
        { path: "/loginNetease", label: "链接网易云", icon: Headset },
        { path: "/loginBili", label: "链接 B 站", icon: VideoCamera },
      ],
    },
    {
      title: "实用工具",
      items: [
        { path: "/download", label: "下载 B 站音视频", icon: Download },
        { path: "/azi", label: "下载审核未通过", icon: Warning },
        { path: "/emoji", label: "表情包大全", icon: PictureFilled },
      ],
    },
  ];
});

const activeMenu = computed(() => route.meta.activeMenu || route.path);
</script>

<template>
  <aside class="sidebar">
    <router-link
      to="/"
      class="sidebar__brand"
      :class="{ 'is-collapsed': collapsed }"
      @click="emit('navigate')"
    >
      <span class="brand-mark">
        <el-icon><Headset /></el-icon>
      </span>
      <span v-if="!collapsed" class="brand-text">
        <strong>BiliPod</strong>
        <span>Podcast Console</span>
      </span>
    </router-link>

    <nav class="sidebar__nav" aria-label="主导航">
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        @select="emit('navigate')"
      >
        <el-menu-item-group
          v-for="section in sections"
          :key="section.title"
          :title="section.title"
        >
          <el-menu-item
            v-for="item in section.items"
            :key="item.path"
            :index="item.path"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <template #title>{{ item.label }}</template>
          </el-menu-item>
        </el-menu-item-group>
      </el-menu>
    </nav>

    <div class="sidebar__footer" :class="{ 'is-collapsed': collapsed }">
      <a
        href="https://github.com/nooblong/bilibili-to-netease-cloud-music"
        target="_blank"
        rel="noopener noreferrer"
        title="GitHub 项目主页"
      >
        <svg
          class="github-icon"
          viewBox="0 0 24 24"
          width="18"
          height="18"
          fill="currentColor"
          aria-hidden="true"
        >
          <path
            d="M12 .5C5.648.5.5 5.648.5 12a11.5 11.5 0 0 0 7.86 10.916c.575.106.786-.25.786-.556 0-.274-.01-1.184-.015-2.148-3.2.696-3.876-1.358-3.876-1.358-.523-1.33-1.278-1.684-1.278-1.684-1.045-.714.08-.7.08-.7 1.155.082 1.762 1.186 1.762 1.186 1.027 1.76 2.694 1.252 3.35.957.104-.745.402-1.253.732-1.541-2.555-.29-5.24-1.278-5.24-5.688 0-1.256.448-2.283 1.184-3.088-.119-.29-.513-1.46.112-3.043 0 0 .965-.309 3.162 1.18a10.99 10.99 0 0 1 5.756 0c2.196-1.489 3.16-1.18 3.16-1.18.626 1.583.232 2.753.113 3.043.737.805 1.183 1.832 1.183 3.088 0 4.42-2.689 5.395-5.252 5.68.413.356.78 1.056.78 2.129 0 1.537-.014 2.777-.014 3.154 0 .308.208.667.792.554A11.502 11.502 0 0 0 23.5 12C23.5 5.648 18.352.5 12 .5Z"
          />
        </svg>
        <span v-if="!collapsed">GitHub 项目主页</span>
      </a>
    </div>
  </aside>
</template>
