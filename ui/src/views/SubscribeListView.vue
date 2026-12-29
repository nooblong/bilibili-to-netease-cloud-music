<script setup>
import { onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowDown,
  Delete,
  EditPen,
  Plus,
  Refresh,
  View,
} from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import LogDialog from "@/components/LogDialog.vue";
import {
  deleteSubscribe,
  getSubscribeLog,
  listSubscribes,
  testSubscribe,
} from "@/api/podcast";
import { useVoicelistOptions } from "@/composables/useVoicelistOptions";
import { useAuthStore } from "@/stores/auth";
import {
  displayValue,
  normalizeLog,
  replaceImageUrl,
  toQueryString,
} from "@/utils/format";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const {
  options: voicelistOptions,
  loading: optionsLoading,
  reload: reloadVoicelistOptions,
} = useVoicelistOptions();

const subscribes = ref([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(10);
const loading = ref(false);
const filterVoiceListId = ref(toQueryString(route.query.voiceListId));
const actionKey = ref("");

const logDialog = reactive({
  visible: false,
  title: "订阅日志",
  content: "",
  loading: false,
});

let requestSeq = 0;

async function loadSubscribes() {
  const seq = ++requestSeq;
  loading.value = true;

  const params = {
    pageNo: page.value,
    pageSize: pageSize.value,
  };
  if (auth.username) params.username = auth.username;
  if (filterVoiceListId.value) params.voiceListId = filterVoiceListId.value;

  try {
    const res = await listSubscribes(params);
    if (seq !== requestSeq) return;
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载订阅列表失败");
    }
    subscribes.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (error) {
    if (seq !== requestSeq) return;
    subscribes.value = [];
    total.value = 0;
    ElMessage.error(error?.message || "加载订阅列表失败");
  } finally {
    if (seq === requestSeq) loading.value = false;
  }
}

watch([page, pageSize], loadSubscribes);

watch(
  () => route.query.voiceListId,
  (value) => {
    const next = toQueryString(value);
    if (next === filterVoiceListId.value) return;
    filterVoiceListId.value = next;
    applyFilter();
  },
);

function applyFilter() {
  const current = toQueryString(route.query.voiceListId);
  if (filterVoiceListId.value !== current) {
    const query = { ...route.query };
    if (filterVoiceListId.value) {
      query.voiceListId = filterVoiceListId.value;
    } else {
      delete query.voiceListId;
    }
    router.replace({ name: "subscribe", query });
  }

  if (page.value !== 1) {
    page.value = 1;
  } else {
    loadSubscribes();
  }
}

function handleSizeChange() {
  page.value = 1;
}

async function refreshAllData() {
  await Promise.all([reloadVoicelistOptions(), loadSubscribes()]);
}

function goCreate() {
  if (!filterVoiceListId.value) {
    ElMessage.warning("请先选择要创建订阅的播客，或从“我的播客”进入");
    return;
  }
  router.push({
    name: "subscribe-create",
    query: { voiceListId: filterVoiceListId.value },
  });
}

function goEdit(row) {
  router.push({ name: "subscribe-edit", params: { id: row.id } });
}

async function handlePreview(row) {
  actionKey.value = `preview-${row.id}`;
  try {
    const res = await testSubscribe(row.id);
    if (res?.code !== 0) {
      throw new Error(res?.message || "预览上传名字失败");
    }
    ElMessage.success("已生成上传名字预览");
    logDialog.title = `上传名字预览 · #${row.id}`;
    logDialog.content = normalizeLog(res.data) || "暂无预览内容";
    logDialog.loading = false;
    logDialog.visible = true;
  } catch (error) {
    ElMessage.error(error?.message || "预览上传名字失败");
  } finally {
    actionKey.value = "";
  }
}

async function handleLog(row) {
  logDialog.title = `订阅日志 · #${row.id}`;
  logDialog.content = "";
  logDialog.loading = true;
  logDialog.visible = true;
  try {
    const res = await getSubscribeLog(row.id);
    if (res?.code !== 0) {
      throw new Error(res?.message || "获取日志失败");
    }
    logDialog.content = normalizeLog(res.data) || "暂无日志内容";
  } catch (error) {
    logDialog.content = `加载日志失败：${error?.message || "未知错误"}`;
  } finally {
    logDialog.loading = false;
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `删除订阅「${row.upName || `#${row.id}`}」后，对应的自动检查与上传规则将不再生效。`,
      "删除订阅",
      {
        type: "warning",
        confirmButtonText: "确认删除",
        cancelButtonText: "取消",
      },
    );
  } catch {
    return;
  }

  actionKey.value = `delete-${row.id}`;
  try {
    const res = await deleteSubscribe(row.id);
    if (res?.code !== 0) {
      throw new Error(res?.message || "删除订阅失败");
    }
    ElMessage.success(res?.message || "订阅已删除");
    if (subscribes.value.length === 1 && page.value > 1) {
      page.value -= 1;
    } else {
      await loadSubscribes();
    }
  } catch (error) {
    ElMessage.error(error?.message || "删除订阅失败");
  } finally {
    actionKey.value = "";
  }
}

function handleCommand(command, row) {
  if (command === "preview") handlePreview(row);
  if (command === "log") handleLog(row);
  if (command === "delete") handleDelete(row);
}

function isEnabled(value) {
  return String(value) === "1";
}

function detailItems(row) {
  return [
    { label: "正则名称", value: displayValue(row.regName) },
    { label: "用户 ID", value: displayValue(row.userId) },
    { label: "订阅 ID", value: displayValue(row.id) },
    { label: "UP ID", value: displayValue(row.upId) },
    { label: "类型描述", value: displayValue(row.typeDesc) },
    { label: "起始时间", value: displayValue(row.fromTime) },
    { label: "结束时间", value: displayValue(row.toTime) },
    { label: "关键词", value: displayValue(row.keyWord) },
    { label: "最小秒数", value: displayValue(row.minSec) },
    { label: "最大秒数", value: displayValue(row.limitSec) },
    { label: "视频排序", value: displayValue(row.videoOrder) },
    { label: "备注", value: displayValue(row.remark) },
    { label: "破解", value: displayValue(row.crack) },
    { label: "使用封面", value: displayValue(row.useVideoCover) },
    { label: "检查分 P", value: displayValue(row.checkPart) },
    { label: "优先级", value: displayValue(row.priority) },
  ];
}

onMounted(loadSubscribes);
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="SUBSCRIPTIONS"
      title="订阅列表"
      description="管理自动追更规则：按 UP 主或收藏夹创建订阅，预览上传名字、查看日志或调整规则。"
    >
      <template #actions>
        <el-button :icon="Refresh" @click="refreshAllData">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="goCreate">
          创建订阅
        </el-button>
      </template>
    </PageHeader>

    <section class="surface-card filter-card">
      <div class="filter-copy">
        <span class="filter-label">按播客筛选</span>
        <p>
          选择具体播客后查看对应的订阅规则，并在创建订阅时自动带入播客 ID。
        </p>
      </div>
      <div class="filter-control">
        <el-select
          v-model="filterVoiceListId"
          class="podcast-select"
          :loading="optionsLoading"
          filterable
          placeholder="选择播客"
          @change="applyFilter"
        >
          <el-option value="" label="全部播客">
            <span class="option-all">全部播客</span>
          </el-option>
          <el-option
            v-for="item in voicelistOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          >
            <div class="voicelist-option">
              <MediaImage :src="item.image" :width="28" :height="28" :radius="8" />
              <span class="voicelist-option__name">{{ item.label }}</span>
              <span class="voicelist-option__id">ID {{ item.id }}</span>
            </div>
          </el-option>
        </el-select>
        <span class="filter-count">共 {{ total }} 条订阅</span>
      </div>
    </section>

    <section class="surface-card table-card">
      <div class="table-card__body">
        <el-table
          v-loading="loading"
          :data="subscribes"
          row-key="id"
          empty-text="暂无订阅"
        >
          <el-table-column label="操作" width="176" fixed="left">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button size="small" :icon="EditPen" @click="goEdit(row)">
                  编辑
                </el-button>
                <el-dropdown
                  trigger="click"
                  @command="handleCommand($event, row)"
                >
                  <el-button
                    size="small"
                    :loading="
                      actionKey === `preview-${row.id}` ||
                      actionKey === `delete-${row.id}`
                    "
                  >
                    更多
                    <el-icon class="el-icon--right"><ArrowDown /></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="preview" :icon="View">
                        预览上传名字
                      </el-dropdown-item>
                      <el-dropdown-item command="log">
                        查看日志
                      </el-dropdown-item>
                      <el-dropdown-item command="delete" divided :icon="Delete">
                        <span class="danger-text">删除订阅</span>
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </template>
          </el-table-column>

          <el-table-column type="expand" width="42">
            <template #default="{ row }">
              <div class="detail-grid">
                <div
                  v-for="item in detailItems(row)"
                  :key="item.label"
                  class="detail-item"
                >
                  <span>{{ item.label }}</span>
                  <strong>{{ item.value }}</strong>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="UP 头像" width="74">
            <template #default="{ row }">
              <el-avatar
                class="up-avatar"
                :size="40"
                shape="square"
                :src="replaceImageUrl(row.upImage)"
              >
                {{ (row.upName || "U").slice(0, 1) }}
              </el-avatar>
            </template>
          </el-table-column>

          <el-table-column
            prop="upName"
            label="UP 主名称"
            min-width="150"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <span class="cell-strong">{{ row.upName || "-" }}</span>
            </template>
          </el-table-column>

          <el-table-column label="类型" width="116">
            <template #default="{ row }">
              <el-tag
                v-if="row.type"
                :type="row.type === 'FAVORITE' ? 'warning' : 'primary'"
                effect="plain"
                round
                size="small"
              >
                {{ row.type }}
              </el-tag>
              <span v-else class="tag-empty">-</span>
            </template>
          </el-table-column>

          <el-table-column label="状态" width="92">
            <template #default="{ row }">
              <el-tag
                :type="isEnabled(row.enable) ? 'success' : 'danger'"
                effect="light"
                round
                size="small"
              >
                {{ isEnabled(row.enable) ? "启用" : "禁用" }}
              </el-tag>
            </template>
          </el-table-column>

          <el-table-column
            prop="channelIds"
            label="合集 / 收藏 ID"
            min-width="140"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              {{ row.channelIds || "-" }}
            </template>
          </el-table-column>

          <el-table-column prop="voiceListId" label="播客 ID" width="112">
            <template #default="{ row }">
              {{ row.voiceListId ?? "-" }}
            </template>
          </el-table-column>

          <el-table-column prop="processTime" label="上次检查时间" width="172">
            <template #default="{ row }">{{ row.processTime || "-" }}</template>
          </el-table-column>

          <el-table-column prop="updateTime" label="更新时间" width="172">
            <template #default="{ row }">{{ row.updateTime || "-" }}</template>
          </el-table-column>

          <template #empty>
            <el-empty :image-size="88" description="暂无订阅">
              <el-button
                v-if="filterVoiceListId"
                type="primary"
                :icon="Plus"
                @click="goCreate"
              >
                为当前播客创建订阅
              </el-button>
            </el-empty>
          </template>
        </el-table>
      </div>

      <div v-if="total > 0" class="pagination-bar">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSizeChange"
        />
      </div>
    </section>

    <LogDialog
      v-model="logDialog.visible"
      :title="logDialog.title"
      :content="logDialog.content"
      :loading="logDialog.loading"
    />
  </div>
</template>

<style scoped>
.filter-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
  padding: 18px 22px;
}

.filter-copy {
  flex: 1;
  min-width: 240px;
}

.filter-label {
  color: var(--text);
  font-size: 13.5px;
  font-weight: 650;
}

.filter-copy p {
  margin-top: 4px;
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.6;
}

.filter-control {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.podcast-select {
  width: 320px;
}

.filter-count {
  color: var(--text-muted);
  font-size: 12.5px;
  white-space: nowrap;
}

.voicelist-option {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.voicelist-option__name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.voicelist-option__id {
  color: var(--text-muted);
  font-size: 12px;
}

.option-all {
  color: var(--text-secondary);
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.row-actions .el-button {
  margin-left: 0;
}

.danger-text {
  color: var(--danger);
}

.tag-empty {
  color: var(--text-muted);
}

.up-avatar {
  border-radius: 12px;
  background: #f1f4fa;
  color: var(--text-muted);
  font-size: 13px;
  font-weight: 650;
}

@media (max-width: 640px) {
  .filter-card {
    padding: 16px;
  }

  .filter-control {
    width: 100%;
  }

  .podcast-select {
    flex: 1;
    width: 100%;
    min-width: 0;
  }

  .filter-count {
    display: none;
  }
}
</style>
