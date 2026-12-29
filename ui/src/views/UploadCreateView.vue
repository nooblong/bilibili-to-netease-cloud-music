<script setup>
import { computed, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  Delete,
  EditPen,
  Link,
  MagicStick,
  VideoPlay,
} from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import { createUpload } from "@/api/podcast";
import { getVideoInfo } from "@/api/bilibili";
import {
  extractUrl,
  replaceImageUrl,
  toQueryString,
} from "@/utils/format";

const route = useRoute();
const router = useRouter();

const voiceListId = computed(() => toQueryString(route.query.voiceListId));

const form = reactive({
  bvid: "BV1VAkmYvEre",
  uploadName: "",
  cidNames: [],
  offset: 0,
  beginSec: 0,
  endSec: 0,
  bitrate: 320000,
  useVideoCover: true,
  privacy: false,
});

const videoInfo = ref(null);
const parsing = ref(false);
const submitting = ref(false);

const namingDialogVisible = ref(false);
const prefix = ref("【阿梓歌】《");
const suffix = ref(
  `》（${new Date().getFullYear()}.${new Date().getMonth() + 1}.${new Date().getDate()}）`,
);

async function handleParse() {
  if (parsing.value) return;

  const parsed = extractUrl(form.bvid);
  if (!parsed) {
    ElMessage.warning("无法识别视频链接，请输入 BV 号或包含 BV 号的 B 站链接");
    return;
  }

  parsing.value = true;
  try {
    const res = await getVideoInfo(parsed);
    if (res?.code !== 0) {
      throw new Error(res?.message || "解析视频失败");
    }
    const data = res.data || {};
    form.bvid = parsed;
    form.uploadName = data.title || "";
    form.cidNames = Array.isArray(data.pages)
      ? data.pages.map((page) => ({
          cid: page.cid,
          name: page.part || "",
        }))
      : [];
    videoInfo.value = data;
    ElMessage.success(`解析成功，共 ${form.cidNames.length} 个分 P`);
  } catch (error) {
    ElMessage.error(error?.message || "解析视频失败");
  } finally {
    parsing.value = false;
  }
}

function removeCidName(index) {
  form.cidNames.splice(index, 1);
}

function stripBeforeFirstSpace() {
  if (!form.cidNames.length) {
    ElMessage.info("请先解析视频，获取分 P 列表");
    return;
  }
  form.cidNames = form.cidNames.map((item) => {
    const name = String(item.name || "");
    const firstSpace = name.indexOf(" ");
    return {
      ...item,
      name: firstSpace === -1 ? name : name.slice(firstSpace + 1),
    };
  });
  ElMessage.success("已去除首个空格前的内容");
}

function applyAffixes() {
  if (!form.cidNames.length) {
    ElMessage.info("请先解析视频，获取分 P 列表");
    return;
  }
  const front = prefix.value;
  const back = suffix.value;
  form.cidNames = form.cidNames.map((item) => ({
    ...item,
    name: `${front}${item.name}${back}`,
  }));
  ElMessage.success("已为全部分 P 套用前后缀");
}

function goBack() {
  router.push({
    name: "upload",
    query: voiceListId.value ? { voiceListId: voiceListId.value } : {},
  });
}

async function handleSubmit() {
  if (submitting.value) return;
  if (!voiceListId.value) {
    ElMessage.warning("缺少播客 ID，请返回上传列表重新选择播客");
    return;
  }
  if (!String(form.bvid || "").trim()) {
    ElMessage.warning("请输入 bvid 或视频链接");
    return;
  }

  const rawId = voiceListId.value;
  const normalizedId = /^\d+$/.test(rawId) ? Number(rawId) : rawId;

  submitting.value = true;
  try {
    const res = await createUpload({
      bvid: form.bvid,
      uploadName: form.uploadName || videoInfo.value?.title || "",
      cidNames: form.cidNames.map((item) => ({
        cid: item.cid,
        name: item.name,
      })),
      offset: Number(form.offset),
      beginSec: Number(form.beginSec),
      endSec: Number(form.endSec),
      bitrate: Number(form.bitrate),
      voiceListId: normalizedId,
      useVideoCover: form.useVideoCover ? 1 : 0,
      privacy: form.privacy ? 1 : 0,
    });
    if (res?.code !== 0) {
      throw new Error(res?.message || "创建上传任务失败");
    }
    ElMessage.success(res?.message || "上传任务已创建");
    goBack();
  } catch (error) {
    ElMessage.error(error?.message || "创建上传任务失败");
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="SINGLE UPLOAD"
      title="单曲上传"
      description="解析 B 站视频并创建一条单曲上传任务，任务会进入上传队列并自动合并到所选播客。"
    >
      <template #actions>
        <el-button :icon="ArrowLeft" @click="goBack">返回上传列表</el-button>
      </template>
    </PageHeader>

    <section v-if="!voiceListId" class="surface-card card-pad">
      <el-empty description="缺少播客 ID，无法创建上传任务">
        <el-button type="primary" @click="router.push({ name: 'voicelist' })">
          去我的播客选择
        </el-button>
      </el-empty>
    </section>

    <el-form
      v-else
      class="create-layout"
      label-position="top"
      @submit.prevent="handleSubmit"
    >
      <div class="create-main">
        <section class="surface-card card-pad">
          <div class="card-head">
            <div>
              <h3>视频来源</h3>
              <p>粘贴 B 站视频链接或 BV 号，解析后会带出标题、封面与分 P 列表</p>
            </div>
            <el-tag effect="plain" round>目标播客 ID · {{ voiceListId }}</el-tag>
          </div>

          <div class="field">
            <label>视频链接 / BV 号</label>
            <el-input
              v-model="form.bvid"
              size="large"
              placeholder="输入 bvid 或含 bvid 的地址"
              clearable
              @keyup.enter.prevent="handleParse"
            >
              <template #append>
                <el-button :icon="Link" :loading="parsing" @click="handleParse">
                  解析视频
                </el-button>
              </template>
            </el-input>
            <small>
              解析失败时会保留已填写的内容，可检查链接后重试。
            </small>
          </div>
        </section>

        <section class="surface-card card-pad">
          <div class="card-head">
            <div>
              <h3>分 P 与名称</h3>
              <p>上传时使用的分 P 列表，可单独修改每个分 P 的 CID 与名称</p>
            </div>
            <div class="card-head__actions">
              <el-tag effect="plain" round type="info">
                共 {{ form.cidNames.length }} 个分 P
              </el-tag>
              <el-button
                :icon="EditPen"
                plain
                @click="namingDialogVisible = true"
              >
                编辑名字前后缀
              </el-button>
            </div>
          </div>

          <div v-if="form.cidNames.length" class="cid-list">
            <div
              v-for="(item, index) in form.cidNames"
              :key="`${item.cid}-${index}`"
              class="cid-row"
            >
              <span class="cid-index">P{{ index + 1 }}</span>
              <el-input v-model="item.cid" placeholder="CID" />
              <el-input v-model="item.name" placeholder="名称" />
              <el-button
                text
                circle
                type="danger"
                :icon="Delete"
                aria-label="删除分 P"
                @click="removeCidName(index)"
              />
            </div>
          </div>

          <div v-else class="cid-empty">
            <el-icon><VideoPlay /></el-icon>
            <p>解析视频后会自动带出分 P 列表；也可以不解析，直接使用默认参数创建任务。</p>
          </div>
        </section>

        <section class="surface-card card-pad">
          <div class="card-head">
            <div>
              <h3>上传参数</h3>
              <p>音量、截取区间与封面等设置，默认值适用于大多数音乐投稿</p>
            </div>
          </div>

          <div class="field-grid">
            <div class="field">
              <label>音量倍数</label>
              <el-input-number
                v-model="form.offset"
                class="full-width"
                :min="0"
                :step="0.1"
                controls-position="right"
              />
              <small>音量变为原来的多少倍</small>
            </div>
            <div class="field">
              <label>开始时间（秒）</label>
              <el-input-number
                v-model="form.beginSec"
                class="full-width"
                :min="0"
                :step="0.1"
                controls-position="right"
              />
              <small>从视频的第几秒开始截取</small>
            </div>
            <div class="field">
              <label>结束时间（秒）</label>
              <el-input-number
                v-model="form.endSec"
                class="full-width"
                :min="0"
                :step="0.1"
                controls-position="right"
              />
              <small>填 0 表示直到视频结束</small>
            </div>
          </div>

          <div class="switch-grid">
            <div class="switch-item">
              <div>
                <strong>使用视频封面</strong>
                <span>关闭后将使用网易云默认封面</span>
              </div>
              <el-switch v-model="form.useVideoCover" />
            </div>
            <div class="switch-item">
              <div>
                <strong>设为隐私歌曲</strong>
                <span>仅自己可见，不对外公开</span>
              </div>
              <el-switch v-model="form.privacy" />
            </div>
          </div>
        </section>

        <div class="form-actions">
          <el-button @click="goBack">取消</el-button>
          <el-button type="primary" native-type="submit" :loading="submitting">
            创建上传任务
          </el-button>
        </div>
      </div>

      <aside class="create-side">
        <section class="surface-card card-pad preview-card">
          <div class="card-head">
            <div>
              <h3>视频预览</h3>
              <p>解析成功后显示视频信息</p>
            </div>
          </div>

          <template v-if="videoInfo">
            <MediaImage
              :src="replaceImageUrl(videoInfo.image)"
              :alt="videoInfo.title"
              :radius="14"
              :height="170"
              preview
            />
            <h4 class="preview-title">{{ videoInfo.title || "未命名视频" }}</h4>
            <div class="preview-meta">
              <el-tag size="small" effect="plain" round>
                {{ form.bvid }}
              </el-tag>
              <el-tag size="small" effect="plain" round type="info">
                {{ form.cidNames.length }} 个分 P
              </el-tag>
            </div>
          </template>

          <div v-else class="preview-empty">
            <el-icon><VideoPlay /></el-icon>
            <p>解析视频后，这里会展示封面、标题与分 P 数量。</p>
          </div>
        </section>

        <section class="surface-card card-pad">
          <div class="card-head">
            <div>
              <h3>支持的输入格式</h3>
              <p>以下形式都可以直接粘贴解析</p>
            </div>
          </div>
          <ul class="format-list">
            <li>https://www.bilibili.com/video/BV1p5N6esEcM/</li>
            <li>www.bilibili.com/video/BV1p5N6esEcM/</li>
            <li>【《xxxx》-哔哩哔哩】https://b23.tv/xxxxxx</li>
            <li>b23.tv/xxxxxx</li>
            <li>BV1p5N6esEcM</li>
          </ul>
        </section>

        <section class="surface-card card-pad tip-card">
          <h3>小提示</h3>
          <p>
            默认比特率为 320k，适合音乐类投稿；若视频包含多个分 P，可先解析再使用“编辑名字前后缀”批量整理名称。
          </p>
        </section>
      </aside>
    </el-form>

    <el-dialog
      v-model="namingDialogVisible"
      title="编辑名字前后缀"
      width="min(620px, 92vw)"
      align-center
      append-to-body
    >
      <div class="naming-dialog">
        <div class="naming-tool">
          <div>
            <h4>去除前缀</h4>
            <p>从名称开头删除到第一个空格（包含空格）。</p>
          </div>
          <el-button
            type="danger"
            plain
            :icon="MagicStick"
            @click="stripBeforeFirstSpace"
          >
            去除首个空格前内容
          </el-button>
        </div>

        <div class="naming-tool naming-tool--stack">
          <div>
            <h4>批量添加前后缀</h4>
            <p>对所有分 P 名称统一加上前缀和后缀，重复点击会重复叠加。</p>
          </div>
          <div class="affix-grid">
            <div class="field">
              <label>前缀</label>
              <el-input v-model="prefix" placeholder="输入前缀" />
            </div>
            <div class="field">
              <label>后缀</label>
              <el-input v-model="suffix" placeholder="输入后缀" />
            </div>
          </div>
          <div>
            <el-button type="primary" :icon="EditPen" @click="applyAffixes">
              套用到全部分 P
            </el-button>
          </div>
        </div>

        <p class="naming-note">
          当前共 {{ form.cidNames.length }} 个分 P，修改会实时反映到表单中。
        </p>
      </div>

      <template #footer>
        <el-button @click="namingDialogVisible = false">完成</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.create-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(300px, 0.8fr);
  gap: 20px;
  align-items: start;
}

.create-main,
.create-side {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.field > label {
  color: var(--text-secondary);
  font-size: 12.5px;
  font-weight: 600;
}

.field small {
  color: var(--text-muted);
  font-size: 11.5px;
  line-height: 1.5;
}

.full-width {
  width: 100%;
}

.cid-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.cid-row {
  display: grid;
  grid-template-columns: 38px minmax(110px, 0.55fr) minmax(0, 1.4fr) 34px;
  gap: 8px;
  align-items: center;
}

.cid-index {
  display: grid;
  place-items: center;
  width: 34px;
  height: 30px;
  border-radius: 8px;
  background: var(--brand-soft);
  color: var(--brand-strong);
  font-size: 11.5px;
  font-weight: 700;
}

.cid-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 24px 16px;
  border: 1px dashed var(--border-strong);
  border-radius: 14px;
  background: var(--surface-soft);
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.7;
  text-align: center;
}

.cid-empty .el-icon {
  color: #b7c0d4;
  font-size: 28px;
}

.field-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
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

.preview-title {
  margin-top: 14px;
  color: var(--text);
  font-size: 14.5px;
  font-weight: 650;
  line-height: 1.55;
  word-break: break-word;
}

.preview-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}

.preview-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 38px 14px;
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.7;
  text-align: center;
}

.preview-empty .el-icon {
  color: #c2cadb;
  font-size: 38px;
}

.format-list {
  margin: 0;
  padding-left: 18px;
  color: var(--text-secondary);
  font-size: 12.5px;
  line-height: 2;
  word-break: break-all;
}

.tip-card h3 {
  font-size: 14px;
  font-weight: 650;
}

.tip-card p {
  margin-top: 8px;
  color: var(--text-muted);
  font-size: 12.5px;
  line-height: 1.8;
}

.naming-dialog {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.naming-tool {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--surface-soft);
}

.naming-tool--stack {
  align-items: stretch;
  flex-direction: column;
}

.naming-tool h4 {
  font-size: 13.5px;
  font-weight: 650;
}

.naming-tool p {
  margin-top: 4px;
  color: var(--text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.affix-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.naming-note {
  color: var(--text-muted);
  font-size: 12px;
}

@media (max-width: 1080px) {
  .create-layout {
    grid-template-columns: 1fr;
  }

  .create-side {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
    align-items: start;
  }
}

@media (max-width: 640px) {
  .field-grid,
  .switch-grid,
  .affix-grid {
    grid-template-columns: 1fr;
  }

  .cid-row {
    grid-template-columns: 34px minmax(0, 1fr) 34px;
  }

  .cid-row .el-input:nth-of-type(1) {
    grid-column: 2;
  }

  .cid-row .el-input:nth-of-type(2) {
    grid-column: 2 / span 2;
    grid-row: 2;
  }

  .cid-row .el-button {
    grid-column: 3;
    grid-row: 1;
  }

  .naming-tool {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
