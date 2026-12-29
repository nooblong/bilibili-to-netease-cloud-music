<script setup>
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { Refresh, Search } from "@element-plus/icons-vue";
import PageHeader from "@/components/PageHeader.vue";
import MediaImage from "@/components/MediaImage.vue";
import { getAllEmoji, getEmojiDetail } from "@/api/bilibili";
import { replaceGifUrl, replaceImageUrl } from "@/utils/format";

const DEFAULT_CATEGORY_ID = "277";

const categories = ref([]);
const categoriesLoading = ref(false);
const selectedId = ref(DEFAULT_CATEGORY_ID);
const emoji = ref([]);
const emojiLoading = ref(false);
const emojiError = ref("");

let emojiSeq = 0;

const selectedCategory = computed(
  () => categories.value.find((item) => item.id === selectedId.value) || null,
);

// SelectV2 使用虚拟列表，避免一次渲染数千个分类选项
const categoryOptions = computed(() =>
  categories.value.map((item) => ({
    value: item.id,
    label: item.text,
    image: replaceImageUrl(item.url),
  })),
);

async function loadCategories() {
  categoriesLoading.value = true;
  try {
    const res = await getAllEmoji();
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载表情包分类失败");
    }
    const list = res?.data?.all_packages;
    categories.value = Array.isArray(list)
      ? list.map((item) => ({
          id: String(item.id),
          text: item.text || `表情包 ${item.id}`,
          url: item.url || "",
        }))
      : [];
  } catch (error) {
    ElMessage.error(error?.message || "加载表情包分类失败");
  } finally {
    categoriesLoading.value = false;
  }
}

async function loadEmoji(id = selectedId.value) {
  if (!id) return;
  const seq = ++emojiSeq;
  emojiLoading.value = true;
  emojiError.value = "";
  emoji.value = [];

  try {
    const res = await getEmojiDetail(id);
    if (seq !== emojiSeq) return;
    if (res?.code !== 0) {
      throw new Error(res?.message || "加载表情失败");
    }
    const packages = res?.data?.packages;
    const list = Array.isArray(packages) ? packages[0]?.emote : [];
    emoji.value = Array.isArray(list) ? list : [];
  } catch (error) {
    if (seq !== emojiSeq) return;
    emojiError.value = error?.message || "加载表情失败";
    ElMessage.error(emojiError.value);
  } finally {
    if (seq === emojiSeq) emojiLoading.value = false;
  }
}

function emojiSrc(item) {
  return item.gif_url ? replaceGifUrl(item.gif_url) : replaceImageUrl(item.url);
}

function emojiName(item) {
  return item.meta?.alias || item.text || "表情";
}

function openEmoji(item) {
  const url = item.gif_url || item.url;
  if (!url) return;
  window.open(url, "_blank", "noopener,noreferrer");
}

onMounted(() => {
  loadCategories();
  loadEmoji(DEFAULT_CATEGORY_ID);
});
</script>

<template>
  <div class="page">
    <PageHeader
      eyebrow="EMOJI LIBRARY"
      title="B 站表情包大全"
      description="搜索并浏览 B 站官方表情包。图片经图片代理加载，如果加载较慢，可点击表情直接前往原链接查看。"
    >
      <template #actions>
        <el-button
          :icon="Refresh"
          :loading="emojiLoading"
          @click="loadEmoji()"
        >
          刷新当前表情
        </el-button>
      </template>
    </PageHeader>

    <section class="surface-card filter-bar">
      <div class="filter-field">
        <span class="filter-label">选择表情包</span>
        <el-select-v2
          v-model="selectedId"
          class="emoji-select"
          :options="categoryOptions"
          :loading="categoriesLoading"
          filterable
          placeholder="搜索表情包名称"
          @change="loadEmoji"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
          <template #default="{ item }">
            <div class="category-option">
              <MediaImage
                :src="item.image"
                :width="28"
                :height="28"
                :radius="7"
                fit="contain"
              />
              <span>{{ item.label }}</span>
            </div>
          </template>
        </el-select-v2>
      </div>

      <div class="filter-stats">
        <div>
          <span>当前分类</span>
          <strong>{{ selectedCategory?.text || "—" }}</strong>
        </div>
        <div>
          <span>表情数量</span>
          <strong>{{ emojiLoading ? "加载中…" : emoji.length }}</strong>
        </div>
      </div>
    </section>

    <div v-if="emojiLoading && !emoji.length" class="emoji-grid">
      <div v-for="n in 12" :key="n" class="surface-card skeleton-tile">
        <el-skeleton animated>
          <template #template>
            <el-skeleton-item variant="image" class="skeleton-image" />
            <el-skeleton-item variant="text" style="margin-top: 12px; width: 70%" />
          </template>
        </el-skeleton>
      </div>
    </div>

    <section v-else-if="emojiError && !emoji.length" class="surface-card empty-block">
      <el-empty :description="emojiError">
        <el-button type="primary" @click="loadEmoji()">重新加载</el-button>
      </el-empty>
    </section>

    <div v-else-if="emoji.length" class="emoji-grid">
      <button
        v-for="item in emoji"
        :key="item.id ?? item.url"
        type="button"
        class="emoji-tile"
        :title="`在新标签页打开：${emojiName(item)}`"
        @click="openEmoji(item)"
      >
        <span class="emoji-thumb">
          <MediaImage
            :src="emojiSrc(item)"
            :alt="emojiName(item)"
            width="100%"
            height="100%"
            :radius="0"
            fit="contain"
          />
          <span class="external-hint">打开原图</span>
        </span>
        <span class="emoji-name">{{ emojiName(item) }}</span>
      </button>
    </div>

    <section v-else class="surface-card empty-block">
      <el-empty description="这个表情包分类下暂无表情" />
    </section>
  </div>
</template>

<style scoped>
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
  padding: 18px 22px;
}

.filter-field {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 260px;
}

.filter-label {
  flex-shrink: 0;
  color: var(--text-secondary);
  font-size: 13px;
  font-weight: 600;
}

.emoji-select {
  flex: 1;
  max-width: 430px;
}

.category-option {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.category-option span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.filter-stats {
  display: flex;
  align-items: center;
  gap: 26px;
}

.filter-stats > div {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.filter-stats span {
  color: var(--text-muted);
  font-size: 11.5px;
}

.filter-stats strong {
  max-width: 200px;
  overflow: hidden;
  color: var(--text);
  font-size: 13.5px;
  font-weight: 650;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.emoji-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(144px, 1fr));
  gap: 16px;
}

.emoji-tile {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 10px 10px 12px;
  border: 1px solid var(--border);
  border-radius: 18px;
  background: #fff;
  box-shadow: var(--shadow-sm);
  cursor: pointer;
  text-align: left;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.emoji-tile:hover,
.emoji-tile:focus-visible {
  border-color: #f8b5c8;
  box-shadow: var(--shadow-md);
  outline: none;
  transform: translateY(-3px);
}

.emoji-thumb {
  position: relative;
  display: block;
  width: 100%;
  aspect-ratio: 1 / 1;
  overflow: hidden;
  border-radius: 11px;
  background-color: #fff;
  background-image:
    linear-gradient(45deg, #f1f3f8 25%, transparent 25%),
    linear-gradient(-45deg, #f1f3f8 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, #f1f3f8 75%),
    linear-gradient(-45deg, transparent 75%, #f1f3f8 75%);
  background-position:
    0 0,
    0 10px,
    10px -10px,
    -10px 0;
  background-size: 20px 20px;
}

.external-hint {
  position: absolute;
  right: 6px;
  bottom: 6px;
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(20, 24, 38, 0.68);
  color: #fff;
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.02em;
  opacity: 0;
  transition: opacity 0.16s ease;
}

.emoji-tile:hover .external-hint,
.emoji-tile:focus-visible .external-hint {
  opacity: 1;
}

.emoji-name {
  display: block;
  margin-top: 9px;
  padding: 0 3px;
  overflow: hidden;
  color: var(--text-secondary);
  font-size: 12.5px;
  font-weight: 550;
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.skeleton-tile {
  padding: 10px 10px 14px;
}

.skeleton-image {
  width: 100%;
  height: auto;
  aspect-ratio: 1 / 1;
  border-radius: 11px;
}

.empty-block {
  padding: 20px;
}

@media (max-width: 720px) {
  .filter-bar {
    padding: 16px;
  }

  .filter-field {
    flex-wrap: wrap;
    width: 100%;
    min-width: 0;
  }

  .emoji-select {
    flex: 1 1 100%;
    max-width: none;
    min-width: 0;
  }

  .filter-stats {
    width: 100%;
    justify-content: space-between;
    gap: 16px;
  }

  .filter-stats strong {
    max-width: 140px;
  }

  .emoji-grid {
    grid-template-columns: repeat(auto-fill, minmax(128px, 1fr));
    gap: 12px;
  }
}
</style>
