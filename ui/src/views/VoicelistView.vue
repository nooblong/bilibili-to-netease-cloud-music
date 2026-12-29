<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { Aim, Bell, Refresh, Upload } from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  checkMyUpJob,
  listVoicelists,
  refreshVoicelists,
} from "@/api/podcast";
import { useAuthStore } from "@/stores/auth";
import { displayValue } from "@/utils/format";

const router = useRouter();
const auth = useAuthStore();

const voicelists = ref([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(10);
const loading = ref(false);
const refreshing = ref(false);
const checkingId = ref(null);

let jumpTimer = null;

async function loadVoicelists() {
  loading.value = true;
  try {
    const res = await listVoicelists({
      pageNo: page.value,
      pageSize: pageSize.value,
      username: auth.username || "nousername",
    });
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载播客列表失败");
    }
    voicelists.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (error) {
    voicelists.value = [];
    total.value = 0;
    ElMessage.error(error?.message || "加载播客列表失败");
  } finally {
    loading.value = false;
  }
}

watch([page, pageSize], loadVoicelists);

function handleSizeChange() {
  page.value = 1;
}

async function handleRefresh() {
  if (refreshing.value) return;
  refreshing.value = true;
  try {
    const res = await refreshVoicelists();
    if (res?.code !== 0) {
      throw new Error(res?.message || "刷新播客列表失败");
    }
    ElMessage.success(res?.message || "播客列表已刷新");
    if (page.value !== 1) {
      page.value = 1;
    } else {
      await loadVoicelists();
    }
  } catch (error) {
    ElMessage.error(error?.message || "刷新播客列表失败");
  } finally {
    refreshing.value = false;
  }
}

function goUpload(item) {
  router.push({
    name: "upload",
    query: { voiceListId: String(item.voicelistId) },
  });
}

function goSubscribe(item) {
  router.push({
    name: "subscribe",
    query: { voiceListId: String(item.voicelistId) },
  });
}

async function handleCheck(item) {
  try {
    await ElMessageBox.confirm(
      `立即检查「${item.voicelistName || item.voicelistId}」的订阅更新？`,
      "立即检查订阅",
      {
        type: "info",
        confirmButtonText: "开始检查",
        cancelButtonText: "取消",
      },
    );
  } catch {
    return;
  }

  checkingId.value = item.voicelistId;
  try {
    const res = await checkMyUpJob(item.voicelistId);
    if (res?.code !== 0) {
      throw new Error(res?.message || "检查订阅失败");
    }
    ElMessage.success("检查任务已提交，3 秒后跳转到上传列表…");
    jumpTimer = window.setTimeout(() => {
      router.push({
        name: "upload",
        query: { voiceListId: String(item.voicelistId) },
      });
    }, 3000);
  } catch (error) {
    ElMessage.error(error?.message || "检查订阅失败");
  } finally {
    checkingId.value = null;
  }
}

onMounted(loadVoicelists);

onBeforeUnmount(() => {
  if (jumpTimer) window.clearTimeout(jumpTimer);
});
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="PODCASTS"
      title="我的播客"
      description="管理已同步到当前账号的 B 站播客，快速进入上传、订阅或立即触发一次订阅检查。"
    >
      <template #actions>
        <el-button :loading="loading && !refreshing" @click="loadVoicelists">
          重新加载
        </el-button>
        <el-button
          type="primary"
          :icon="Refresh"
          :loading="refreshing"
          @click="handleRefresh"
        >
          从 B 站刷新播客
        </el-button>
      </template>
    </PageHeader>

    <div v-loading="loading && voicelists.length > 0" class="voicelist-body">
      <div v-if="voicelists.length" class="voicelist-grid">
        <article
          v-for="item in voicelists"
          :key="item.voicelistId"
          class="podcast-card surface-card"
        >
          <div class="podcast-card__top">
            <MediaImage
              :src="item.voicelistImage"
              :alt="item.voicelistName"
              :width="84"
              :height="84"
              :radius="18"
            />
            <div class="podcast-info">
              <h3 :title="item.voicelistName">
                {{ item.voicelistName || "未命名播客" }}
              </h3>
              <span class="podcast-id">ID · {{ item.voicelistId }}</span>
              <div class="podcast-stats">
                <div>
                  <span>上传数</span>
                  <strong>{{ displayValue(item.uploadCount) }}</strong>
                </div>
                <div>
                  <span>订阅数</span>
                  <strong>{{ displayValue(item.subscribeNum) }}</strong>
                </div>
              </div>
            </div>
          </div>

          <div class="podcast-actions">
            <el-button type="primary" :icon="Upload" @click="goUpload(item)">
              上传操作
            </el-button>
            <el-button :icon="Bell" @click="goSubscribe(item)">
              订阅操作
            </el-button>
            <el-button
              plain
              :icon="Aim"
              :loading="checkingId === item.voicelistId"
              :disabled="checkingId !== null && checkingId !== item.voicelistId"
              @click="handleCheck(item)"
            >
              立即检查订阅
            </el-button>
          </div>
        </article>
      </div>

      <div v-else-if="loading" class="voicelist-skeleton">
        <div v-for="n in 4" :key="n" class="surface-card skeleton-card">
          <el-skeleton animated :rows="3" />
        </div>
      </div>

      <div v-else class="surface-card empty-card">
        <el-empty description="还没有播客，先从 B 站同步一次播客列表吧">
          <el-button
            type="primary"
            :icon="Refresh"
            :loading="refreshing"
            @click="handleRefresh"
          >
            从 B 站刷新播客
          </el-button>
        </el-empty>
      </div>
    </div>

    <div v-if="total > 0" class="surface-card pagination-card">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        background
        @size-change="handleSizeChange"
      />
    </div>
  </div>
</template>

<style scoped>
.voicelist-body {
  min-height: 200px;
  border-radius: 18px;
}

.voicelist-grid,
.voicelist-skeleton {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(330px, 1fr));
  gap: 18px;
}

.podcast-card {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 20px;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.podcast-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
}

.podcast-card__top {
  display: flex;
  gap: 15px;
  min-width: 0;
}

.podcast-info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.podcast-info h3 {
  display: -webkit-box;
  overflow: hidden;
  color: var(--text);
  font-size: 16px;
  font-weight: 680;
  line-height: 1.45;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.podcast-id {
  margin-top: 5px;
  color: var(--text-muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.podcast-stats {
  display: flex;
  gap: 22px;
  margin-top: auto;
  padding-top: 8px;
}

.podcast-stats div {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.podcast-stats span {
  color: var(--text-muted);
  font-size: 11px;
}

.podcast-stats strong {
  color: var(--text);
  font-size: 17px;
  font-weight: 700;
}

.podcast-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 16px;
  border-top: 1px solid var(--border);
}

.podcast-actions .el-button {
  flex: 1 1 auto;
  margin-left: 0;
}

.skeleton-card {
  padding: 20px;
}

.empty-card {
  padding: 18px;
}

@media (max-width: 520px) {
  .voicelist-grid,
  .voicelist-skeleton {
    grid-template-columns: 1fr;
  }

  .podcast-actions .el-button {
    flex: 1 1 100%;
  }
}
</style>
