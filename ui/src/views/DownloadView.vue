<script setup>
import { computed, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  Download,
  Headset,
  Link,
  Search,
  VideoCamera,
} from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import { downloadAll, getVideoInfo } from "@/api/bilibili";
import { extractUrl, replaceImageUrl } from "@/utils/format";
import {
  buildProxyDownloadUrl,
  triggerBrowserDownload,
} from "@/utils/download";

const inputValue = ref("BV1G63d6CEyB");
const loading = ref(false);
const bvid = ref("");
const videoInfo = ref(null);
const downloadKey = ref(null);

const pages = computed(() =>
  Array.isArray(videoInfo.value?.pages) ? videoInfo.value.pages : [],
);

async function handleParse() {
  if (loading.value) return;

  const parsed = extractUrl(inputValue.value);
  if (!parsed) {
    ElMessage.warning("无法识别链接，请输入 BV 号或包含 BV 号的 B 站视频地址");
    return;
  }

  loading.value = true;
  try {
    const res = await getVideoInfo(parsed);
    if (res?.code !== 0) {
      throw new Error(res?.message || "解析视频失败");
    }
    if (!res.data) {
      throw new Error("未获取到视频信息");
    }
    bvid.value = parsed;
    videoInfo.value = res.data;
    ElMessage.success(`解析成功，共 ${videoInfo.value?.pages?.length || 0} 个分 P`);
  } catch (error) {
    ElMessage.error(error?.message || "解析视频失败");
  } finally {
    loading.value = false;
  }
}

async function handleDownload(cid, type, part) {
  if (downloadKey.value) return;
  const key = `${cid}:${type}`;
  downloadKey.value = key;

  try {
    const res = await downloadAll({ bvid: bvid.value, cid, type });
    if (res?.code === 0 && res.data) {
      triggerBrowserDownload(buildProxyDownloadUrl(res.data, part, type));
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

async function handleDirectDownload(cid, part) {
  if (downloadKey.value) return;
  const key = `${cid}:h5`;
  downloadKey.value = key;

  try {
    const res = await downloadAll({ bvid: bvid.value, cid, type: "h5" });
    if (res?.code === 0 && res.data) {
      window.open(res.data, "_blank", "noopener");
      ElMessage.success(res.message || "已打开直链下载");
    } else {
      throw new Error(res?.message || "获取下载链接失败");
    }
  } catch (error) {
    ElMessage.error(error?.message || "获取下载链接失败");
  } finally {
    downloadKey.value = null;
  }
}
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="DOWNLOADER"
      title="下载 B 站音视频"
      description="输入 B 站视频链接或 BV 号，解析后按分 P 下载音频、视频或直链文件。"
    />

    <section class="surface-card card-pad parse-card">
      <div class="card-head">
        <div>
          <h3>解析视频链接</h3>
          <p>支持 BV 号、完整视频链接、b23.tv 短链以及分享文案中的链接</p>
        </div>
      </div>

      <div class="parse-row">
        <el-input
          v-model="inputValue"
          size="large"
          placeholder="输入 bvid 或含 bvid 的地址，例如：https://www.bilibili.com/video/BVxxxxxx"
          clearable
          @keyup.enter="handleParse"
        >
          <template #prefix>
            <el-icon><Link /></el-icon>
          </template>
        </el-input>
        <el-button
          type="primary"
          size="large"
          :icon="Search"
          :loading="loading"
          @click="handleParse"
        >
          解析视频
        </el-button>
      </div>

      <div class="format-tips">
        <span>支持格式</span>
        <div class="format-chips">
          <code>https://www.bilibili.com/video/BV1p5N6esEcM/</code>
          <code>www.bilibili.com/video/BV1p5N6esEcM/</code>
          <code>【《xxxx》-哔哩哔哩】https://b23.tv/xxxxxx</code>
          <code>b23.tv/xxxxxx</code>
          <code>BV1p5N6esEcM</code>
        </div>
      </div>
    </section>

    <template v-if="videoInfo">
      <section class="surface-card card-pad">
        <div class="video-main">
          <MediaImage
            :src="replaceImageUrl(videoInfo.image)"
            :alt="videoInfo.title"
            :width="168"
            :height="108"
            :radius="14"
          />
          <div class="video-info">
            <h3>{{ videoInfo.title || "未命名视频" }}</h3>
            <div class="video-meta">
              <el-tag effect="plain" round>{{ bvid }}</el-tag>
              <span>共 {{ pages.length }} 个分 P</span>
            </div>
          </div>
        </div>
      </section>

      <section class="surface-card table-card">
        <div class="table-card__head">
          <div>
            <h3>分 P 列表</h3>
            <p>
              直链下载推荐 mp4；音频 m4a 通过代理下载，视频 mp4 不含音频，flv 含音频。
            </p>
          </div>
        </div>

        <div class="table-card__body">
          <el-table :data="pages" row-key="cid" empty-text="该视频没有可下载的分 P">
            <el-table-column label="分 P" width="82">
              <template #default="{ $index }">
                <span class="part-index">P{{ $index + 1 }}</span>
              </template>
            </el-table-column>

            <el-table-column prop="part" label="名称" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="cell-strong">{{ row.part || "未命名分 P" }}</span>
              </template>
            </el-table-column>

            <el-table-column label="下载操作" min-width="590">
              <template #default="{ row }">
                <div class="download-actions">
                  <el-button
                    type="primary"
                    :icon="Download"
                    :loading="downloadKey === `${row.cid}:h5`"
                    :disabled="
                      downloadKey !== null && downloadKey !== `${row.cid}:h5`
                    "
                    @click="handleDirectDownload(row.cid, row.part)"
                  >
                    直链下载 mp4
                  </el-button>
                  <el-button
                    :icon="Headset"
                    :loading="downloadKey === `${row.cid}:m4a`"
                    :disabled="
                      downloadKey !== null && downloadKey !== `${row.cid}:m4a`
                    "
                    @click="handleDownload(row.cid, 'm4a', row.part)"
                  >
                    下载音频 m4a
                  </el-button>
                  <el-button
                    :icon="VideoCamera"
                    :loading="downloadKey === `${row.cid}:mp4`"
                    :disabled="
                      downloadKey !== null && downloadKey !== `${row.cid}:mp4`
                    "
                    @click="handleDownload(row.cid, 'mp4', row.part)"
                  >
                    下载视频 mp4（无音频）
                  </el-button>
                  <el-button
                    :icon="VideoCamera"
                    :loading="downloadKey === `${row.cid}:flv`"
                    :disabled="
                      downloadKey !== null && downloadKey !== `${row.cid}:flv`
                    "
                    @click="handleDownload(row.cid, 'flv', row.part)"
                  >
                    下载视频 flv（有音频）
                  </el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>
    </template>

    <section v-else class="surface-card empty-hero">
      <el-empty
        :image-size="100"
        description="输入 B 站视频链接并解析，即可在这里选择分 P 下载"
      />
    </section>
  </div>
</template>

<style scoped>
.parse-row {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.parse-row .el-input {
  flex: 1;
  min-width: 240px;
}

.parse-row .el-button {
  flex-shrink: 0;
}

.format-tips {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed var(--border);
}

.format-tips > span {
  color: var(--text-muted);
  font-size: 12px;
  line-height: 26px;
  white-space: nowrap;
}

.format-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.format-chips code {
  padding: 3px 8px;
  border: 1px solid var(--border);
  border-radius: 7px;
  background: var(--surface-soft);
  color: var(--text-secondary);
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 11.5px;
  line-height: 1.6;
  word-break: break-all;
}

.video-main {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.video-info {
  flex: 1;
  min-width: 200px;
}

.video-info h3 {
  color: var(--text);
  font-size: 17px;
  font-weight: 680;
  line-height: 1.55;
  word-break: break-word;
}

.video-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 10px;
  color: var(--text-secondary);
  font-size: 12.5px;
}

.part-index {
  display: inline-grid;
  place-items: center;
  min-width: 40px;
  padding: 3px 8px;
  border-radius: 8px;
  background: var(--brand-soft);
  color: var(--brand-strong);
  font-size: 12px;
  font-weight: 700;
}

.download-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.download-actions .el-button {
  margin-left: 0;
}

.empty-hero {
  padding: 14px;
}

@media (max-width: 640px) {
  .parse-row .el-button {
    width: 100%;
  }
}
</style>
