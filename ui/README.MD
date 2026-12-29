# btncm · bilibili-to-netease-cloud-music-ui

将 B 站内容同步到网易云音乐播客的前端管理台。项目已从 React + Refine + Ant Design 重构为 **Vue 3 + Element Plus + Pinia + Vue Router + Axios**，后端接口保持不变。

## 技术栈

- Vue 3（全部使用组合式 API 与 `<script setup>`，不使用 TSX）
- Element Plus + `@element-plus/icons-vue`
- Pinia（认证状态与 localStorage 同步）
- Vue Router 4（路由守卫、旧地址兼容重定向）
- Axios（统一实例、自动附加 `Access-Token`、响应解包与错误归一化）
- Vite 7

## 快速开始

```bash
npm install
npm run dev      # http://localhost:5174
npm run build    # 构建并同步产物到 Spring Boot 静态目录
npm run preview
```

- `npm run build`：Vite 先输出到 `dist/`，随后 `scripts/sync-to-spring.mjs` 清空并拷贝到上一级 Spring Boot 的 `src/main/resources/static`（即 `../src/main/resources/static`）。需要自定义位置时，用环境变量 `SPRING_STATIC_DIR` 指定目标目录；只构建不同步可用 `npm run build:only`。
- 开发服务器代理配置位于 `vite.config.js`：`/api` 直接透传到后端（后端接口已统一挂在 `/api` 前缀下），默认 `http://127.0.0.1:8080`，可通过环境变量 `VITE_API_TARGET` 覆盖。
- 打包后由 Spring Boot 直接托管：访问后端地址即可打开管理台，刷新任意前端路由（如 `/upload/create`）会回退到 `index.html`，`/api/**` 仍由 Java 后端处理。
- Docker 构建方式不变：`Dockerfile` 使用 Node 20 构建静态资源，`nginx.conf` 将 `/api/` 原样转发到 `http://java:8080`（保留 `/api` 前缀），并支持 SPA history 回退。

## 页面与路由

| 页面 | 路由 | 说明 |
| --- | --- | --- |
| 登录 / 注册 | `/login`、`/register` | 登录成功写入 token 与用户名；注册成功回到登录页并预填用户名 |
| 账号详情 | `/statistics` | 运行统计、解锁状态、下单弹窗、发电订单、关联账号、改密/改名、注销、上传队列 |
| 我的播客 | `/voicelist` | 播客卡片、刷新播客列表、立即检查订阅（3 秒后跳到上传列表） |
| 上传列表 | `/upload` | 按播客筛选、分页、展开详情、重新上传、日志、清空等待任务 |
| 单曲上传 | `/upload/create?voiceListId=` | 解析视频、编辑分 P 名称/前后缀、提交上传任务 |
| 订阅列表 | `/subscribe` | 按播客筛选、分页、编辑、预览上传名字、日志、删除 |
| 创建订阅 | `/subscribe/create?voiceListId=` | UP 主 / 收藏夹、合集过滤、名称模板与时间/秒数范围 |
| 编辑订阅 | `/subscribe/:id/edit` | 修改启用状态、匹配规则、检查时间与上传选项 |
| 链接网易云 | `/loginNetease` | 查看绑定状态、粘贴 `MUSIC_A_T / MUSIC_U / MUSIC_R_T`、Cookie 教程 |
| 链接 B 站 | `/loginBili` | 查看绑定状态、扫码登录（3 秒轮询）、粘贴 Cookie、Cookie 教程 |
| 下载 B 站音视频 | `/download` | 解析视频并按分 P 直链下载或通过代理下载 m4a/mp4/flv |
| 下载审核未通过 | `/azi` | 查看 `ONLY_SELF_SEE` 记录并下载音频 |
| 表情包大全 | `/emoji` | 公开页面，虚拟列表承载数千个分类，按分类加载表情并跳转原图 |

旧版地址（`/voicelistList`、`/uploadList`、`/subscribeList` 及其子路由）会保留 query 重定向到新地址；`/forgot-password` 因后端无对应接口重定向到登录页。

## 目录结构

```text
src/
├── api/                 # Axios 实例与按模块拆分的接口（auth/system/podcast/netmusic/bilibili）
├── components/          # AppSidebar、AuthShell、PageHeader、MediaImage、LogDialog
├── composables/         # useVoicelistOptions（播客下拉选项）
├── layouts/             # AppLayout（侧边栏折叠、移动端抽屉、顶部用户栏、退出登录）
├── router/              # 路由表、登录守卫、旧路径重定向、页面标题
├── stores/              # Pinia 实例与 auth store（token/username 等 localStorage 持久化）
├── styles/              # 全局设计变量、Element Plus 主题覆盖、布局与共享样式
├── utils/               # 图片代理、链接提取、日期、日志格式化、下载链接拼接
├── views/               # 页面组件（auth/ 下为登录与注册）
├── App.vue
└── main.js
```

## 接口与本地存储

- 所有接口统一走 `/api`，请求拦截器自动读取 `localStorage.token` 并附加 `Access-Token` 请求头。
- 保留原有 localStorage 键：`token`、`username`、`loginNetease`、`loginBili`；退出登录或注销时全部清除。
- 侧边栏折叠状态单独保存在 `sidebarCollapsed`，与认证无关。
- 下载代理域名保持为 `https://dl.29922992.xyz/`（`src/utils/download.js`），修复了旧版直链拼接中 `contentType` 多出引号的问题。
- 所有页面均无需登录即可访问（侧边栏始终展示全部入口）；需要权限的操作由后端接口返回未登录错误，前端按接口错误提示。已登录用户访问登录/注册页会跳转到账号详情页。
