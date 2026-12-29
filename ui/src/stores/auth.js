import { defineStore } from "pinia";
import { login as loginApi, register as registerApi } from "@/api/auth";

export const STORAGE_KEYS = Object.freeze({
  token: "token",
  username: "username",
  loginNetease: "loginNetease",
  loginBili: "loginBili",
});

const readStorage = (key) => localStorage.getItem(key) || "";

export const useAuthStore = defineStore("auth", {
  state: () => ({
    token: readStorage(STORAGE_KEYS.token),
    username: readStorage(STORAGE_KEYS.username),
    loginNetease: Boolean(readStorage(STORAGE_KEYS.loginNetease)),
    loginBili: Boolean(readStorage(STORAGE_KEYS.loginBili)),
  }),

  getters: {
    isAuthenticated: (state) => Boolean(state.token),
    initial: (state) => (state.username || "U").trim().charAt(0).toUpperCase() || "U",
  },

  actions: {
    setSession(token, username) {
      this.token = token;
      this.username = username || "";
      localStorage.setItem(STORAGE_KEYS.token, this.token);
      localStorage.setItem(STORAGE_KEYS.username, this.username);
    },

    clearSession() {
      this.token = "";
      this.username = "";
      this.loginNetease = false;
      this.loginBili = false;
      Object.values(STORAGE_KEYS).forEach((key) => localStorage.removeItem(key));
    },

    async login(payload) {
      const res = await loginApi(payload);
      if (res?.code !== 0 || !res?.data) {
        throw new Error(res?.message || "用户名或密码错误");
      }
      this.setSession(res.data, payload.username);
      return res;
    },

    async register(payload) {
      const res = await registerApi(payload);
      if (res?.code !== 0) {
        throw new Error(res?.message || "注册失败");
      }
      return res;
    },

    logout() {
      this.clearSession();
    },
  },
});
