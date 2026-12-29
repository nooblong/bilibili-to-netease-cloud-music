import { ref } from "vue";
import { listVoicelists } from "@/api/podcast";
import { useAuthStore } from "@/stores/auth";

/**
 * 当前账号下的播客下拉选项，供上传/订阅列表筛选使用。
 */
export function useVoicelistOptions() {
  const auth = useAuthStore();
  const options = ref([]);
  const loading = ref(false);

  async function loadOptions() {
    if (!auth.username) {
      options.value = [];
      return;
    }
    loading.value = true;
    try {
      const res = await listVoicelists({
        pageNo: 1,
        pageSize: 100,
        username: auth.username,
      });
      const records = res?.data?.records || [];
      options.value = records.map((item) => ({
        value: String(item.voicelistId),
        label: item.voicelistName || `播客 ${item.voicelistId}`,
        image: item.voicelistImage || "",
        id: item.voicelistId,
      }));
    } catch {
      options.value = [];
    } finally {
      loading.value = false;
    }
  }

  loadOptions();

  return { options, loading, reload: loadOptions };
}
