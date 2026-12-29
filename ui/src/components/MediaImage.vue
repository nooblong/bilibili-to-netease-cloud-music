<script setup>
import { Picture } from "@element-plus/icons-vue";

const props = defineProps({
  src: { type: String, default: "" },
  alt: { type: String, default: "" },
  width: { type: [String, Number], default: "100%" },
  height: { type: [String, Number], default: undefined },
  radius: { type: [String, Number], default: 12 },
  fit: { type: String, default: "cover" },
  preview: { type: Boolean, default: false },
});

const toSize = (value) => (typeof value === "number" ? `${value}px` : value);

const imageStyle = {
  width: toSize(props.width),
  height: props.height !== undefined ? toSize(props.height) : undefined,
  borderRadius: toSize(props.radius),
};
</script>

<template>
  <el-image
    class="media-image"
    :src="src"
    :alt="alt"
    :fit="fit"
    :style="imageStyle"
    :preview-src-list="preview && src ? [src] : []"
    preview-teleported
    hide-on-click-modal
  >
    <template #placeholder>
      <div class="media-placeholder">
        <el-icon><Picture /></el-icon>
      </div>
    </template>
    <template #error>
      <div class="media-placeholder">
        <el-icon><Picture /></el-icon>
      </div>
    </template>
  </el-image>
</template>
