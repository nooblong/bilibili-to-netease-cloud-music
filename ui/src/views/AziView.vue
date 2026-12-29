<script setup>
import { computed, onMounted, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { ElMessage } from "element-plus";
import { Download, Refresh } from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import { downloadAll } from "@/api/bilibili";
import { listUploads } from "@/api/podcast";
import {
  buildProxyDownloadUrl,
  triggerBrowserDownload,
} from "@/utils/download";
import { displayValue, toQueryString } from "@/utils/format";

const route = useRoute();

const DEFAULT_VOICE_LIST_ID = "1219565522";

const voiceListId = computed(
  () => toQueryString(route.query.voiceListId) || DEFAULT_VOICE_LIST_ID,
);

const rows = ref([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(10);
const loading = ref(false);
const downloadKey = ref(null);

let requestSeq = 0;

async function loadList() {
  const seq = ++requestSeq;
  loading.value = true;
  try {
    const res = await listUploads({
      pageNo: page.value,
      pageSize: pageSize.value,
      voiceListId: voiceListId.value,
      musicStatus: "ONLY_SELF_SEE",
    });
    if (seq !== requestSeq) return;
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载审核未通过列表失败");
    }
    rows.value = res.data?.records || [];
    total.value = Number(res.data?.total || 0);
  } catch (error) {
    if (seq !== requestSeq) return;
    rows.value = [];
    total.value = 0;
    ElMessage.error(error?.message || "加载审核未通过列表失败");
  } finally {
    if (seq === requestSeq) loading.value = false;
  }
}

watch([page, pageSize], loadList);

watch(voiceListId, () => {
  if (page.value !== 1) {
    page.value = 1;
  } else {
    loadList();
  }
});

function handleSizeChange() {
  page.value = 1;
}

async function handleDownload(row) {
  if (downloadKey.value) return;
  const key = `${row.cid}:m4a`;
  downloadKey.value = key;

  try {
    const res = await downloadAll({
      bvid: row.bvid,
      cid: row.cid,
      type: "m4a",
      id: row.id,
    });
    if (res?.code === 0 && res.data) {
      triggerBrowserDownload(
        buildProxyDownloadUrl(res.data, row.mergeTitle, "m4a"),
      );
      ElMessage.success(res.message || "已开始下载");
    } else {
      throw new Error(res?.message || "获取下载链接失败");
    }
  } catch (error) {
    ElMessage.error(error?.message || "获取下载链接失败");
  } finally {
    downloadKey.value = null;
  }
}

onMounted(loadList);
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="REVIEW REQUIRED"
      title="下载审核未通过"
      description="查看审核状态为 ONLY_SELF_SEE 的歌曲并下载音频文件，便于重新处理或留档。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="loadList">
          刷新
        </el-button>
      </template>
    </PageHeader>

    <section class="surface-card table-card">
      <div class="table-card__head">
        <div>
          <h3>审核未通过列表</h3>
          <p>
            当前播客 ID：{{ voiceListId }} · 仅展示 ONLY_SELF_SEE 状态
          </p>
        </div>
        <span class="head-count">共 {{ total }} 条记录</span>
      </div>

      <div class="table-card__body">
        <el-table
          v-loading="loading"
          :data="rows"
          row-key="id"
          empty-text="暂无审核未通过的记录"
        >
          <el-table-column label="操作" width="164" fixed="left">
            <template #default="{ row }">
              <el-button
                type="primary"
                plain
                size="small"
                :icon="Download"
                :loading="downloadKey === `${row.cid}:m4a`"
                :disabled="
                  downloadKey !== null && downloadKey !== `${row.cid}:m4a`
                "
                @click="handleDownload(row)"
              >
                下载音频 .m4a
              </el-button>
            </template>
          </el-table-column>

          <el-table-column
            prop="mergeTitle"
            label="名称"
            min-width="240"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <span class="cell-strong">{{ row.mergeTitle || "-" }}</span>
            </template>
          </el-table-column>

          <el-table-column label="审核状态" width="136">
            <template #default="{ row }">
              <el-tag type="danger" effect="light" round size="small">
                {{ row.musicStatus || "ONLY_SELF_SEE" }}
              </el-tag>
            </template>
          </el-table-column>

          <el-table-column label="下载次数" width="104">
            <template #default="{ row }">
              {{ displayValue(row.instanceId) }}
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
            <el-empty :image-size="88" description="暂无审核未通过的记录" />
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
  </div>
</template>

<style scoped>
.head-count {
  color: var(--text-muted);
  font-size: 12.5px;
  white-space: nowrap;
}
</style>
