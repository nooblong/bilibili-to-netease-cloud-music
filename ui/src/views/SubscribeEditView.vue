<script setup>
import { onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { ArrowLeft } from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import { getSubscribe, updateSubscribe } from "@/api/podcast";

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const saving = ref(false);
const loadError = ref("");

const meta = reactive({
  id: "",
  upName: "",
  upId: "",
  type: "",
  voiceListId: "",
  videoOrder: "",
  priority: "",
  bitrate: 320000,
});

const form = reactive({
  enable: false,
  channelIds: "",
  regName: "",
  processTime: "",
  fromTime: "",
  toTime: "",
  keyWord: "",
  minSec: "",
  limitSec: "",
  remark: "",
  useVideoCover: false,
  checkPart: false,
});

function toBoolean(value) {
  return (
    value === true ||
    value === 1 ||
    value === "1" ||
    String(value).toLowerCase() === "true"
  );
}

async function fetchRecord() {
  loading.value = true;
  loadError.value = "";
  try {
    const res = await getSubscribe(route.params.id);
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载订阅详情失败");
    }
    const record = res.data;
    if (!record) {
      throw new Error("订阅不存在或已被删除");
    }

    Object.assign(meta, {
      id: record.id ?? "",
      upName: record.upName ?? "",
      upId: record.upId ?? "",
      type: record.type ?? "",
      voiceListId: record.voiceListId ?? "",
      videoOrder: record.videoOrder ?? "",
      priority: record.priority ?? "",
      bitrate: record.bitrate ?? 320000,
    });

    Object.assign(form, {
      enable: toBoolean(record.enable),
      channelIds: record.channelIds ?? "",
      regName: record.regName ?? "",
      processTime: record.processTime ?? "",
      fromTime: record.fromTime ?? "",
      toTime: record.toTime ?? "",
      keyWord: record.keyWord ?? "",
      minSec: record.minSec ?? "",
      limitSec: record.limitSec ?? "",
      remark: record.remark ?? "",
      useVideoCover: toBoolean(record.useVideoCover),
      checkPart: toBoolean(record.checkPart),
    });
  } catch (error) {
    loadError.value = error?.message || "加载订阅详情失败";
    ElMessage.error(loadError.value);
  } finally {
    loading.value = false;
  }
}

function goBack() {
  router.push({ name: "subscribe" });
}

async function handleSubmit() {
  if (saving.value || loading.value || loadError.value) return;

  saving.value = true;
  try {
    const res = await updateSubscribe(route.params.id, {
      id: meta.id,
      upName: meta.upName,
      upId: meta.upId,
      type: meta.type,
      enable: form.enable ? 1 : 0,
      channelIds: form.channelIds,
      voiceListId: meta.voiceListId,
      regName: form.regName,
      processTime: form.processTime,
      fromTime: form.fromTime,
      toTime: form.toTime,
      keyWord: form.keyWord,
      minSec: form.minSec,
      limitSec: form.limitSec,
      videoOrder: meta.videoOrder,
      remark: form.remark,
      useVideoCover: form.useVideoCover ? 1 : 0,
      checkPart: form.checkPart ? 1 : 0,
      priority: meta.priority,
      bitrate: meta.bitrate,
    });
    if (res?.code !== 0) {
      throw new Error(res?.message || "保存订阅失败");
    }
    ElMessage.success(res?.message || "订阅已更新");
    goBack();
  } catch (error) {
    ElMessage.error(error?.message || "保存订阅失败");
  } finally {
    saving.value = false;
  }
}

onMounted(fetchRecord);
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="EDIT SUBSCRIPTION"
      title="编辑订阅"
      :description="
        meta.id
          ? `正在编辑订阅 #${meta.id}${meta.upName ? ` · ${meta.upName}` : ''}，修改保存后立即生效。`
          : '调整订阅的匹配规则、检查时间与上传选项。'
      "
    >
      <template #actions>
        <el-button :icon="ArrowLeft" @click="goBack">返回订阅列表</el-button>
      </template>
    </PageHeader>

    <section v-if="loading" class="surface-card card-pad">
      <el-skeleton animated :rows="8" />
    </section>

    <section v-else-if="loadError" class="surface-card card-pad">
      <el-empty :description="loadError">
        <el-button type="primary" @click="fetchRecord">重新加载</el-button>
        <el-button @click="goBack">返回列表</el-button>
      </el-empty>
    </section>

    <el-form
      v-else
      class="edit-form"
      label-position="top"
      @submit.prevent="handleSubmit"
    >
      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>基本信息</h3>
            <p>订阅 ID、来源、播客与排序字段为只读信息</p>
          </div>
          <el-tag
            :type="form.enable ? 'success' : 'danger'"
            effect="light"
            round
          >
            {{ form.enable ? "启用中" : "已禁用" }}
          </el-tag>
        </div>

        <div class="field-grid field-grid--four">
          <div class="field">
            <label>订阅 ID</label>
            <el-input :model-value="meta.id" disabled />
          </div>
          <div class="field">
            <label>UP 主名称</label>
            <el-input :model-value="meta.upName" disabled />
          </div>
          <div class="field">
            <label>UP ID</label>
            <el-input :model-value="meta.upId" disabled />
          </div>
          <div class="field">
            <label>类型</label>
            <el-input :model-value="meta.type" disabled />
          </div>

          <div class="field">
            <label>播客 ID</label>
            <el-input :model-value="meta.voiceListId" disabled />
          </div>
          <div class="field">
            <label>视频排序</label>
            <el-input :model-value="meta.videoOrder" disabled />
          </div>
          <div class="field">
            <label>优先级</label>
            <el-input :model-value="meta.priority" disabled />
          </div>
          <div class="field">
            <label>订阅状态</label>
            <div class="switch-box">
              <span>{{ form.enable ? "已启用" : "已禁用" }}</span>
              <el-switch
                v-model="form.enable"
                active-text="启用"
                inactive-text="禁用"
                inline-prompt
              />
            </div>
          </div>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>匹配与筛选</h3>
            <p>控制合集范围、名称模板以及标题关键词</p>
          </div>
        </div>

        <div class="field">
          <label>合集 / 收藏 ID</label>
          <el-input
            v-model="form.channelIds"
            placeholder="多个 ID 用英文逗号分割"
          />
          <small>
            对应创建订阅时保留的合集或收藏夹 ID，一般由解析自动生成，不建议随意编辑。
          </small>
        </div>

        <div class="field-grid field-grid--two match-grid">
          <div class="field">
            <label>正则名称</label>
            <el-input v-model="form.regName" placeholder="{title}" />
            <small>
              双大括号内输入正则会对整个标题进行匹配，保留 {title} 使用原标题。
            </small>
          </div>
          <div class="field">
            <label>关键词</label>
            <el-input
              v-model="form.keyWord"
              placeholder="标题存在此内容才上传（可留空）"
            />
            <small>留空表示不限制关键词。</small>
          </div>
          <div class="field">
            <label>最小秒数</label>
            <el-input v-model="form.minSec" placeholder="可留空" />
          </div>
          <div class="field">
            <label>最大秒数</label>
            <el-input v-model="form.limitSec" placeholder="可留空" />
          </div>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>检查与时间范围</h3>
            <p>修改上次检查时间可以重新扫描并上传更早的视频</p>
          </div>
        </div>

        <div class="field-grid field-grid--three">
          <div class="field">
            <label>上次检查时间</label>
            <el-input
              v-model="form.processTime"
              placeholder="YYYY-MM-DD HH:mm:ss"
            />
            <small>修改此项可重新上传更早的视频</small>
          </div>
          <div class="field">
            <label>订阅起始时间</label>
            <el-input v-model="form.fromTime" placeholder="2010-01-01 00:00:00" />
            <small>只处理该时间之后发布的视频</small>
          </div>
          <div class="field">
            <label>订阅结束时间</label>
            <el-input v-model="form.toTime" placeholder="2077-01-01 00:00:00" />
            <small>只处理该时间之前发布的视频</small>
          </div>
        </div>
      </section>

      <section class="surface-card card-pad">
        <div class="card-head">
          <div>
            <h3>上传选项</h3>
            <p>封面与多 P 视频处理方式，可按需添加备注</p>
          </div>
        </div>

        <div class="field">
          <label>备注</label>
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="3"
            placeholder="可选备注，仅用于标记该订阅"
          />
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
        <el-button type="primary" native-type="submit" :loading="saving">
          保存修改
        </el-button>
      </div>
    </el-form>
  </div>
</template>

<style scoped>
.edit-form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.field-grid {
  display: grid;
  gap: 16px;
}

.field-grid--four {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.field-grid--three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.field-grid--two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.match-grid {
  margin-top: 16px;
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

.switch-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  height: 32px;
  padding: 0 10px 0 12px;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: var(--surface-soft);
  color: var(--text-secondary);
  font-size: 12.5px;
}

.switch-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-top: 16px;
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

@media (max-width: 1080px) {
  .field-grid--four {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 780px) {
  .field-grid--four,
  .field-grid--three,
  .field-grid--two,
  .switch-grid {
    grid-template-columns: 1fr;
  }
}
</style>
