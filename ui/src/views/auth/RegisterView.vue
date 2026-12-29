<script setup>
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { Lock, User } from "@element-plus/icons-vue";
import AuthShell from "@/components/AuthShell.vue";
import { useAuthStore } from "@/stores/auth";

const router = useRouter();
const auth = useAuthStore();

const formRef = ref();
const loading = ref(false);
const form = reactive({
  username: "",
  password: "",
  confirmPassword: "",
});

function validateConfirmPassword(rule, value, callback) {
  if (!value) {
    callback(new Error("请再次输入密码"));
  } else if (value !== form.password) {
    callback(new Error("两次输入的密码不一致"));
  } else {
    callback();
  }
}

const rules = {
  username: [{ required: true, message: "请输入用户名", trigger: "blur" }],
  password: [{ required: true, message: "请输入密码", trigger: "blur" }],
  confirmPassword: [
    { required: true, validator: validateConfirmPassword, trigger: "blur" },
  ],
};

async function handleSubmit() {
  if (loading.value || !formRef.value) return;

  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  try {
    const username = form.username.trim();
    const res = await auth.register({ username, password: form.password });
    ElMessage.success(res?.message || "注册成功，请登录");
    await router.replace({ name: "login", query: { username } });
  } catch (error) {
    ElMessage.error(error?.message || "注册失败，请稍后重试");
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <AuthShell>
    <div class="auth-head">
      <span class="auth-kicker">加入 BiliPod</span>
      <h2>创建账号</h2>
      <p>注册后即可绑定网易云与 B 站账号，开始同步你的播客。</p>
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
          placeholder="设置一个用户名"
          :prefix-icon="User"
          autocomplete="username"
          clearable
        />
      </el-form-item>

      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          placeholder="设置登录密码"
          :prefix-icon="Lock"
          autocomplete="new-password"
          show-password
        />
      </el-form-item>

      <el-form-item label="确认密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          placeholder="再次输入密码"
          :prefix-icon="Lock"
          autocomplete="new-password"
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
        注册
      </el-button>
    </el-form>

    <p class="auth-switch">
      已有账号？
      <router-link :to="{ name: 'login' }">去登录</router-link>
    </p>
  </AuthShell>
</template>
