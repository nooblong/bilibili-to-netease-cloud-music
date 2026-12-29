<script setup>
import { reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { Lock, User } from "@element-plus/icons-vue";
import AuthShell from "@/components/AuthShell.vue";
import { useAuthStore } from "@/stores/auth";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const formRef = ref();
const loading = ref(false);
const form = reactive({
  username: typeof route.query.username === "string" ? route.query.username : "",
  password: "",
});

const rules = {
  username: [{ required: true, message: "请输入用户名", trigger: "blur" }],
  password: [{ required: true, message: "请输入密码", trigger: "blur" }],
};

function resolveRedirect() {
  const redirect = route.query.redirect;
  if (
    typeof redirect === "string" &&
    redirect.startsWith("/") &&
    !redirect.startsWith("//")
  ) {
    return redirect;
  }
  return "/statistics";
}

async function handleSubmit() {
  if (loading.value || !formRef.value) return;

  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  try {
    await auth.login({
      username: form.username.trim(),
      password: form.password,
    });
    ElMessage.success("登录成功");
    await router.replace(resolveRedirect());
  } catch (error) {
    ElMessage.error(error?.message || "登录失败，请稍后重试");
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <AuthShell>
    <div class="auth-head">
      <span class="auth-kicker">欢迎回来</span>
      <h2>登录账号</h2>
      <p>使用你的 BiliPod 账号继续管理播客、上传任务与订阅。</p>
    </div>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      size="large"
      hide-required-asterisk
      @submit.prevent="handleSubmit"
    >
      <el-form-item label="用户名" prop="username">
        <el-input
          v-model="form.username"
          placeholder="请输入用户名"
          :prefix-icon="User"
          autocomplete="username"
          clearable
        />
      </el-form-item>

      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          placeholder="请输入密码"
          :prefix-icon="Lock"
          autocomplete="current-password"
          show-password
        />
      </el-form-item>

      <el-button
        type="primary"
        size="large"
        class="auth-submit"
        native-type="submit"
        :loading="loading"
      >
        登录
      </el-button>
    </el-form>

    <p class="auth-switch">
      还没有账号？
      <router-link :to="{ name: 'register' }">立即注册</router-link>
    </p>
  </AuthShell>
</template>
