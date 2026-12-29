<script setup>
import { computed, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { ArrowLeft, Delete, Search } from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import { createSubscribe } from "@/api/podcast";
import {
  getFavoriteList,
  getUpChannels,
  getUpUserInfo,
} from "@/api/bilibili";
import {
  formatDate,
  replaceImageUrl,
  toQueryString,
} from "@/utils/format";

const route = useRoute();
const router = useRouter();

const voiceListId = computed(() => toQueryString(route.query.voiceListId));

const form = reactive({
  type: "UP",
  upId: "6906052",
  channelIds: [],
  regName: "{title}",
  minSec: "",
  limitSec: "",
  bitrate: 320000,
  fromTime: "2010-01-01 00:00:00",
  toTime: "2077-01-01 00:00:00",
  processTime: formatDate(new Date()),
  keyWord: "",
  videoOrder: "PUB_NEW_FIRST_THEN_OLD",
  useVideoCover: true,
  checkPart: false,
});

const typeOptions = [
  { label: "UP 主投稿", value: "UP" },
  { label: "我的收藏夹", value: "FAVORITE" },
];

const videoOrderOptions = [
  { label: "新发布优先", value: "PUB_NEW_FIRST_THEN_OLD" },
  { label: "旧发布优先", value: "PUB_OLD_FIRST_THEN_NEW" },
];

const upInfo = ref(null);
const parsing = ref(false);
const submitting = ref(false);
const filterCollection = ref(false);
const channelLoading = ref(false);
const channelFetched = ref(false);
const favoriteFetched = ref(false);

function resetSourceState() {
  upInfo.value = null;
  form.channelIds = [];
  filterCollection.value = false;
  channelLoading.value = false;
  channelFetched.value = false;
  favoriteFetched.value = false;
}

function handleTypeChange() {
  resetSourceState();
}

function handleFilterCollectionChange(value) {
  channelFetched.value = false;
  form.channelIds = [];
  if (!value) return;
  if (!String(form.upId ?? "").trim()) {
    ElMessage.warning("请输入 UP 主 ID");
    filterCollection.value = false;
    return;
  }
  fetchUpChannels();
}

function applyChannels(res, requestedUpId) {
  if (res?.code !== 0) {
    ElMessage.error(res?.message || "获取 UP 的合集失败");
    return;
  }
  // 忽略过期响应（UP 主 ID 已变更或已关闭过滤合集）
  if (String(form.upId ?? "").trim() !== requestedUpId || !filterCollection.value) {
    return;
  }
  channelFetched.value = true;
  const channels = Array.isArray(res?.data?.data) ? res.data.data : [];
  form.channelIds = channels.map((item) => ({
    id: item.id_ ?? item.id ?? "",
    name: item.meta?.name ?? item.name ?? "",
  }));
  if (!form.channelIds.length) {
    ElMessage.info("该 UP 主暂无可用的合集");
  }
}

async function fetchUpChannels() {
  if (channelLoading.value) return;
  const upId = String(form.upId ?? "").trim();
  if (!upId) {
    ElMessage.warning("请输入 UP 主 ID");
    return;
  }

  channelLoading.value = true;
  channelFetched.value = false;
  try {
    const res = await getUpChannels(upId);
    applyChannels(res, upId);
  } catch (error) {
    ElMessage.error(error?.message || "获取 UP 的合集失败");
  } finally {
    channelLoading.value = false;
  }
}

function removeChannel(index) {
  form.channelIds.splice(index, 1);
}

async function handleParseUp() {
  if (parsing.value) return;

  const upId = String(form.upId ?? "").trim();
  if (!upId) {
    ElMessage.warning("请输入 UP 主 ID");
    return;
  }

  parsing.value = true;
  channelFetched.value = false;
  favoriteFetched.value = false;

  const needChannels = form.type === "UP" && filterCollection.value;
  const needFavorite = form.type === "FAVORITE";
  if (needChannels) channelLoading.value = true;

  try {
    const requests = [getUpUserInfo(upId)];
    if (needChannels) requests.push(getUpChannels(upId));
    if (needFavorite) requests.push(getFavoriteList(upId));

    const [userRes, extraRes] = await Promise.all(requests);

    if (userRes?.code !== 0) {
      ElMessage.error(userRes?.message || "获取 UP 信息失败");
    } else {
      upInfo.value = userRes?.data?.data ?? userRes?.data ?? null;
    }

    if (!extraRes) return;

    if (form.type === "UP") {
      applyChannels(extraRes, upId);
    } else {
      if (extraRes?.code !== 0) {
        ElMessage.error(extraRes?.message || "获取 UP 的收藏夹失败");
        return;
      }
      favoriteFetched.value = true;
      const list = Array.isArray(extraRes?.data?.data?.list)
        ? extraRes.data.data.list
        : [];
      form.channelIds = list.map((item) => ({
        id: item.id ?? "",
        name: item.title ?? "",
      }));
    }
  } catch (error) {
    ElMessage.error(error?.message || "解析失败，请稍后重试");
  } finally {
    parsing.value = false;
    if (needChannels) channelLoading.value = false;
  }
}

function goBack() {
  router.push({
    name: "subscribe",
    query: voiceListId.value ? { voiceListId: voiceListId.value } : {},
  });
}

async function handleSubmit() {
  if (submitting.value) return;
  if (!voiceListId.value) {
    ElMessage.warning("缺少播客 ID，请返回订阅列表重新选择播客");
    return;
  }

  const upId = String(form.upId ?? "").trim();
  if (!upId) {
    ElMessage.warning("请输入 UP 主 ID");
    return;
  }

  const rawId = voiceListId.value;
  const normalizedId = /^\d+$/.test(rawId) ? Number(rawId) : rawId;

  submitting.value = true;
  try {
    const res = await createSubscribe({
      type: form.type,
      upId,
      regName: form.regName,
      voiceListId: normalizedId,
      minSec: form.minSec,
      limitSec: form.limitSec,
      bitrate: Number(form.bitrate),
      fromTime: form.fromTime,
      toTime: form.toTime,
      processTime: form.processTime,
      keyWord: form.keyWord,
      videoOrder: form.videoOrder,
      useVideoCover: form.useVideoCover ? 1 : 0,
      checkPart: form.checkPart ? 1 : 0,
      channelIdsList: form.channelIds.map((item) => ({
        id: item.id,
        name: item.name,
      })),
      channelIds: null,
    });
    if (res?.code !== 0) {
      throw new Error(res?.message || "创建订阅失败");
    }
    ElMessage.success(res?.message || "订阅创建成功");
    router.push({
      name: "subscribe",
      query: { voiceListId: voiceListId.value },
    });
  } catch (error) {
    ElMessage.error(error?.message || "创建订阅失败");
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="NEW SUBSCRIPTION"
      title="创建订阅"
      description="按 UP 主投稿或公开收藏夹创建自动追更规则，新视频会按名称模板进入上传任务。"
    >
      <template #actions>
        <el-button :icon="ArrowLeft" @click="goBack">返回订阅列表</el-button>
      </template>
    </PageHeader>

    <section v-if="!voiceListId" class="surface-card card-pad">
      <el-empty description="缺少播客 ID，无法创建订阅">
        <el-button type="primary" @click="router.push({ name: 'subscribe' })">
          返回订阅列表
        </el-button>
      </el-empty>
    </section>

    <el-form
      v-else
      class="subscribe-form"
      label-position="top"
      @submit.prevent="handleSubmit"
    >
      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>订阅来源</h3>
            <p>选择订阅类型并输入 UP 主 ID，解析后可确认头像与合集 / 收藏夹列表</p>
          </div>
          <el-tag effect="plain" round>目标播客 ID · {{ voiceListId }}</el-tag>
        </div>

        <div class="source-grid">
          <div class="field">
            <label>订阅类型</label>
            <el-select
              v-model="form.type"
              class="full-width"
              @change="handleTypeChange"
            >
              <el-option
                v-for="item in typeOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
            <small>
              {{
                form.type === "UP"
                  ? "订阅 UP 主的新投稿，可只保留指定的合集。"
                  : "读取 UP 主的公开收藏夹，只上传保留在列表中的收藏夹。"
              }}
            </small>
          </div>

          <div class="field">
            <label>UP 主 ID</label>
            <div class="parse-row">
              <el-input
                v-model="form.upId"
                placeholder="输入 UP 主 ID"
                clearable
                @keyup.enter.prevent="handleParseUp"
              />
              <el-button
                type="primary"
                plain
                :icon="Search"
                :loading="parsing"
                @click="handleParseUp"
              >
                解析 UP 主
              </el-button>
            </div>
            <small>解析用于确认 UP 主信息；开启过滤合集会自动获取合集列表。</small>
          </div>
        </div>

        <div v-if="upInfo" class="up-preview">
          <MediaImage
            :src="replaceImageUrl(upInfo.face)"
            :alt="upInfo.name"
            :width="62"
            :height="62"
            radius="50%"
          />
          <div>
            <strong>{{ upInfo.name || "未知 UP 主" }}</strong>
            <span>UP ID · {{ form.upId }}</span>
          </div>
        </div>

        <div v-if="form.type === 'UP'" class="option-row">
          <div>
            <strong>过滤合集</strong>
            <span>开启后会自动获取该 UP 主的合集列表，可移除不想上传的合集。</span>
          </div>
          <el-switch
            v-model="filterCollection"
            :loading="channelLoading"
            @change="handleFilterCollectionChange"
          />
        </div>

        <div v-if="form.type === 'UP' && filterCollection" class="channel-panel">
          <div class="channel-head">
            <span>只上传以下合集</span>
            <el-tag effect="plain" round size="small">
              {{ form.channelIds.length }} 个
            </el-tag>
          </div>
          <div v-if="form.channelIds.length" class="channel-list">
            <div
              v-for="(channel, index) in form.channelIds"
              :key="`${channel.id}-${index}`"
              class="channel-row"
            >
              <span class="channel-index">{{ index + 1 }}</span>
              <span class="channel-id">ID {{ channel.id }}</span>
              <span class="channel-name" :title="channel.name">
                {{ channel.name || "未命名合集" }}
              </span>
              <el-button
                text
                circle
                type="danger"
                :icon="Delete"
                aria-label="移除合集"
                @click="removeChannel(index)"
              />
            </div>
          </div>
          <p v-else class="channel-empty">
            {{
              channelLoading
                ? "正在获取合集列表…"
                : channelFetched
                  ? "暂无可上传的合集，可重新解析获取，或关闭过滤合集。"
                  : "开启过滤合集后将自动获取合集列表。"
            }}
          </p>
        </div>

        <div v-if="form.type === 'FAVORITE'" class="channel-panel">
          <div class="channel-head">
            <span>只上传以下收藏夹</span>
            <el-tag effect="plain" round size="small">
              {{ form.channelIds.length }} 个
            </el-tag>
          </div>
          <div v-if="form.channelIds.length" class="channel-list">
            <div
              v-for="(channel, index) in form.channelIds"
              :key="`${channel.id}-${index}`"
              class="channel-row"
            >
              <span class="channel-index">{{ index + 1 }}</span>
              <span class="channel-id">ID {{ channel.id }}</span>
              <span class="channel-name" :title="channel.name">
                {{ channel.name || "未命名收藏夹" }}
              </span>
              <el-button
                text
                circle
                type="danger"
                :icon="Delete"
                aria-label="移除收藏夹"
                @click="removeChannel(index)"
              />
            </div>
          </div>
          <p v-else class="channel-empty">
            {{
              favoriteFetched
                ? "收藏夹列表为空，请确认已打开收藏夹隐私设置后重新解析。"
                : "点击“解析 UP 主”读取公开收藏夹列表。"
            }}
          </p>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>名称与筛选规则</h3>
            <p>控制视频标题如何转换为上传名称，以及哪些视频会被选中</p>
          </div>
        </div>

        <div class="field">
          <label>正则名称</label>
          <el-input
            v-model="form.regName"
            placeholder="{title}"
            clearable
          />
          <small>
            双大括号内输入正则会对整个标题进行匹配；保留 {title} 表示使用原标题。
          </small>
        </div>

        <div class="field-grid field-grid--two">
          <div class="field">
            <label>关键词</label>
            <el-input
              v-model="form.keyWord"
              placeholder="标题存在此内容才上传（可留空）"
              clearable
            />
          </div>

          <div class="field">
            <label>视频顺序</label>
            <el-select v-model="form.videoOrder" class="full-width">
              <el-option
                v-for="item in videoOrderOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </div>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>上传范围与参数</h3>
            <p>按视频时长与发布时间范围筛选要上传的内容</p>
          </div>
          <el-tag effect="plain" round type="info">默认比特率 320k</el-tag>
        </div>

        <div class="field-grid">
          <div class="field">
            <label>播客 ID</label>
            <el-input :model-value="voiceListId" disabled />
          </div>
          <div class="field">
            <label>最小秒数</label>
            <el-input v-model="form.minSec" placeholder="例如 30" />
          </div>
          <div class="field">
            <label>最大秒数</label>
            <el-input v-model="form.limitSec" placeholder="例如 3600" />
          </div>

          <div class="field">
            <label>开始时间</label>
            <el-input v-model="form.fromTime" placeholder="2010-01-01 00:00:00" />
            <small>只处理该时间之后发布的视频</small>
          </div>
          <div class="field">
            <label>结束时间</label>
            <el-input v-model="form.toTime" placeholder="2077-01-01 00:00:00" />
            <small>只处理该时间之前发布的视频</small>
          </div>
          <div class="field">
            <label>上次检查时间</label>
            <el-input
              v-model="form.processTime"
              placeholder="YYYY-MM-DD HH:mm:ss"
            />
            <small>修改此项可重新上传更早的视频</small>
          </div>
        </div>

        <div class="switch-grid">
          <div class="switch-item">
            <div>
              <strong>使用视频封面</strong>
              <span>关闭后使用网易云默认封面</span>
            </div>
            <el-switch v-model="form.useVideoCover" />
          </div>
          <div class="switch-item">
            <div>
              <strong>上传全部分 P</strong>
              <span>仅多 P 视频需要开启，单 P 视频不要选</span>
            </div>
            <el-switch v-model="form.checkPart" />
          </div>
        </div>
      </section>

      <div class="form-actions">
        <el-button @click="goBack">取消</el-button>
        <el-button type="primary" native-type="submit" :loading="submitting">
          创建订阅
        </el-button>
      </div>
    </el-form>
  </div>
</template>

<style scoped>
.subscribe-form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.source-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  align-items: start;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}

.field > label {
  color: var(--text-secondary);
  font-size: 12.5px;
  font-weight: 600;
}

.field small {
  color: var(--text-muted);
  font-size: 11.5px;
  line-height: 1.6;
}

.full-width {
  width: 100%;
}

.parse-row {
  display: flex;
  gap: 8px;
}

.parse-row .el-input {
  flex: 1;
  min-width: 0;
}

.up-preview {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 16px;
  padding: 14px 16px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--surface-soft);
}

.up-preview strong {
  display: block;
  font-size: 14.5px;
  font-weight: 650;
  word-break: break-word;
}

.up-preview span {
  display: block;
  margin-top: 3px;
  color: var(--text-muted);
  font-size: 12px;
}

.option-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 16px;
  padding: 14px 16px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--surface-soft);
}

.option-row strong {
  display: block;
  font-size: 13px;
  font-weight: 620;
}

.option-row span {
  display: block;
  margin-top: 3px;
  color: var(--text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.channel-panel {
  margin-top: 14px;
  padding: 14px 16px;
  border: 1px dashed var(--border-strong);
  border-radius: 14px;
  background: #fbfcff;
}

.channel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  color: var(--text);
  font-size: 13px;
  font-weight: 620;
}

.channel-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-height: 290px;
  overflow: auto;
}

.channel-row {
  display: grid;
  grid-template-columns: 28px 124px minmax(0, 1fr) 32px;
  gap: 8px;
  align-items: center;
  padding: 6px 8px 6px 10px;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: #fff;
}

.channel-index {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 7px;
  background: var(--brand-soft);
  color: var(--brand-strong);
  font-size: 11.5px;
  font-weight: 700;
}

.channel-id {
  overflow: hidden;
  color: var(--text-secondary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.channel-name {
  overflow: hidden;
  color: var(--text);
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.channel-empty {
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.7;
}

.field-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.field-grid--two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin-top: 16px;
}

.switch-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-top: 18px;
}

.switch-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 14px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--surface-soft);
}

.switch-item strong {
  display: block;
  font-size: 13px;
  font-weight: 620;
}

.switch-item span {
  display: block;
  margin-top: 3px;
  color: var(--text-muted);
  font-size: 11.5px;
  line-height: 1.5;
}

.form-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 780px) {
  .source-grid,
  .field-grid,
  .field-grid--two,
  .switch-grid {
    grid-template-columns: 1fr;
  }

  .channel-row {
    grid-template-columns: 28px 96px minmax(0, 1fr) 32px;
  }
}

@media (max-width: 480px) {
  .parse-row {
    flex-direction: column;
  }

  .option-row {
    align-items: flex-start;
  }
}
</style>
