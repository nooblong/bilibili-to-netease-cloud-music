<script setup>
import { onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { Delete, Plus, Refresh } from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import LogDialog from "@/components/LogDialog.vue";
import {
  deleteAllWait,
  getUploadLog,
  listUploads,
  restartUpload,
} from "@/api/podcast";
import { useVoicelistOptions } from "@/composables/useVoicelistOptions";
import { useAuthStore } from "@/stores/auth";
import { displayValue, normalizeLog, toQueryString } from "@/utils/format";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const {
  options: voicelistOptions,
  loading: optionsLoading,
  reload: reloadVoicelistOptions,
} = useVoicelistOptions();

const uploads = ref([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(10);
const loading = ref(false);
const filterVoiceListId = ref(toQueryString(route.query.voiceListId));
const restartingId = ref(null);
const deletingWait = ref(false);

const logDialog = reactive({
  visible: false,
  title: "上传日志",
  content: "",
  loading: false,
});

let requestSeq = 0;

async function loadUploads() {
  const seq = ++requestSeq;
  loading.value = true;

  const params = {
    pageNo: page.value,
    pageSize: pageSize.value,
    username: auth.username || "",
  };
  if (filterVoiceListId.value) {
    params.voiceListId = filterVoiceListId.value;
  }

  try {
    const res = await listUploads(params);
    if (seq !== requestSeq) return;
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载上传列表失败");
    }
    uploads.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (error) {
    if (seq !== requestSeq) return;
    uploads.value = [];
    total.value = 0;
    ElMessage.error(error?.message || "加载上传列表失败");
  } finally {
    if (seq === requestSeq) loading.value = false;
  }
}

watch([page, pageSize], loadUploads);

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
    router.replace({ name: "upload", query });
  }

  if (page.value !== 1) {
    page.value = 1;
  } else {
    loadUploads();
  }
}

function handleSizeChange() {
  page.value = 1;
}

async function refreshAllData() {
  await Promise.all([reloadVoicelistOptions(), loadUploads()]);
}

function goCreate() {
  if (!filterVoiceListId.value) {
    ElMessage.warning("请先选择要上传到的播客，或从“我的播客”进入");
    return;
  }
  router.push({
    name: "upload-create",
    query: { voiceListId: filterVoiceListId.value },
  });
}

async function handleDeleteWait() {
  try {
    await ElMessageBox.confirm(
      "将删除所有上传状态为“等待”的单曲，该操作通常用于误上传。确定继续吗？",
      "清空等待任务",
      {
        type: "warning",
        confirmButtonText: "确认删除",
        cancelButtonText: "取消",
      },
    );
  } catch {
    return;
  }

  deletingWait.value = true;
  try {
    const res = await deleteAllWait();
    if (res?.code !== 0) {
      throw new Error(res?.message || "清空等待任务失败");
    }
    ElMessage.success(res?.message || "等待任务已清除");
    if (page.value !== 1) {
      page.value = 1;
    } else {
      await loadUploads();
    }
  } catch (error) {
    ElMessage.error(error?.message || "清空等待任务失败");
  } finally {
    deletingWait.value = false;
  }
}

async function handleRestart(row) {
  try {
    await ElMessageBox.confirm(
      `将重新上传「${row.mergeTitle || `任务 #${row.id}`}」。是否继续？`,
      "重新上传",
      {
        type: "info",
        confirmButtonText: "重新上传",
        cancelButtonText: "取消",
      },
    );
  } catch {
    return;
  }

  restartingId.value = row.id;
  try {
    const res = await restartUpload(row.id);
    if (res?.code !== 0) {
      throw new Error(res?.message || "重新上传失败");
    }
    ElMessage.success(res?.message || "已重新加入上传队列");
    await loadUploads();
  } catch (error) {
    ElMessage.error(error?.message || "重新上传失败");
  } finally {
    restartingId.value = null;
  }
}

async function handleLog(row) {
  logDialog.title = `上传日志 · #${row.id}`;
  logDialog.content = "";
  logDialog.visible = true;
  logDialog.loading = true;
  try {
    const res = await getUploadLog(row.id);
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

function uploadStatusType(value) {
  if (!value) return "info";
  if (value === "成功") return "success";
  const text = String(value);
  if (text.includes("等待") || text.includes("上传中") || text.includes("处理中")) {
    return "warning";
  }
  return "danger";
}

function musicStatusType(value) {
  if (!value) return "info";
  return value === "ONLINE" ? "success" : "danger";
}

function detailItems(row) {
  return [
    { label: "用户名", value: displayValue(row.userName) },
    { label: "订阅 ID", value: displayValue(row.subscribeId) },
    { label: "用户 ID", value: displayValue(row.userId) },
    { label: "播客 ID", value: displayValue(row.voiceListId) },
    { label: "音量", value: displayValue(row.offset) },
    { label: "开始秒", value: displayValue(row.beginSec) },
    { label: "结束秒", value: displayValue(row.endSec) },
    { label: "优先级", value: displayValue(row.priority) },
    { label: "使用视频封面", value: displayValue(row.useVideoCover) },
    { label: "隐私", value: displayValue(row.privacy) },
    { label: "上传次数", value: displayValue(row.uploadRetryTimes) },
    { label: "更新时间", value: displayValue(row.updateTime) },
  ];
}

onMounted(loadUploads);
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="UPLOADS"
      title="上传列表"
      description="查看单曲上传任务、审核状态与上传日志，支持按播客筛选、重新上传和清理等待任务。"
    >
      <template #actions>
        <el-button :icon="Refresh" @click="refreshAllData">刷新</el-button>
        <el-button
          type="danger"
          plain
          :icon="Delete"
          :loading="deletingWait"
          @click="handleDeleteWait"
        >
          清空等待任务
        </el-button>
        <el-button type="primary" :icon="Plus" @click="goCreate">
          单曲上传
        </el-button>
      </template>
    </PageHeader>

    <section class="surface-card filter-card">
      <div class="filter-copy">
        <span class="filter-label">按播客筛选</span>
        <p>
          选择具体播客后，可查看该播客下的上传记录，并在创建单曲上传时自动带入播客 ID。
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
        <span class="filter-count">共 {{ total }} 条记录</span>
      </div>
    </section>

    <section class="surface-card table-card">
      <div class="table-card__body">
        <el-table
          v-loading="loading"
          :data="uploads"
          row-key="id"
          empty-text="暂无上传记录"
        >
          <el-table-column label="操作" width="170" fixed="left">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button
                  size="small"
                  :loading="restartingId === row.id"
                  :disabled="restartingId !== null && restartingId !== row.id"
                  @click="handleRestart(row)"
                >
                  重新上传
                </el-button>
                <el-button size="small" type="primary" link @click="handleLog(row)">
                  日志
                </el-button>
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

          <el-table-column prop="id" label="ID" width="84" />

          <el-table-column
            label="合并名称"
            min-width="230"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <span class="cell-strong">{{ row.mergeTitle || "-" }}</span>
            </template>
          </el-table-column>

          <el-table-column
            prop="subscribeName"
            label="订阅名称"
            min-width="140"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              {{ row.subscribeName || "-" }}
            </template>
          </el-table-column>

          <el-table-column label="上传状态" width="112">
            <template #default="{ row }">
              <el-tag
                v-if="row.statusDesc"
                :type="uploadStatusType(row.statusDesc)"
                effect="light"
                round
                size="small"
              >
                {{ row.statusDesc }}
              </el-tag>
              <span v-else class="tag-empty">-</span>
            </template>
          </el-table-column>

          <el-table-column label="审核状态" width="116">
            <template #default="{ row }">
              <el-tag
                v-if="row.musicStatus"
                :type="musicStatusType(row.musicStatus)"
                effect="light"
                round
                size="small"
              >
                {{ row.musicStatus }}
              </el-tag>
              <span v-else class="tag-empty">-</span>
            </template>
          </el-table-column>

          <el-table-column prop="bvid" label="BVID" width="150">
            <template #default="{ row }">{{ row.bvid || "-" }}</template>
          </el-table-column>

          <el-table-column prop="cid" label="CID" width="110">
            <template #default="{ row }">{{ row.cid || "-" }}</template>
          </el-table-column>

          <el-table-column prop="createTime" label="创建时间" width="172">
            <template #default="{ row }">{{ row.createTime || "-" }}</template>
          </el-table-column>

          <template #empty>
            <el-empty :image-size="88" description="暂无上传记录" />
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
  gap: 2px;
}

.row-actions .el-button {
  margin-left: 0;
}

.tag-empty {
  color: var(--text-muted);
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
