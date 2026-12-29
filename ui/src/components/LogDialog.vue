<script setup>
import { computed } from "vue";

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: "日志详情" },
  content: { type: String, default: "" },
  loading: { type: Boolean, default: false },
});

const emit = defineEmits(["update:modelValue"]);

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit("update:modelValue", value),
});
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="min(860px, 92vw)"
    align-center
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading" class="log-view-wrap">
      <pre class="log-view">{{ content || (loading ? "" : "暂无日志内容") }}</pre>
    </div>
  </el-dialog>
</template>
