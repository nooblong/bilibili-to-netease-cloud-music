import axios from "axios";

export const API_BASE_URL = "/api";
export const TOKEN_KEY = "token";

const http = axios.create({
  baseURL: API_BASE_URL,
});

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) {
    if (typeof config.headers?.set === "function") {
      config.headers.set("Access-Token", token);
    } else {
      config.headers = config.headers || {};
      config.headers["Access-Token"] = token;
    }
  }
  return config;
});

http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const payload = error.response?.data;
    const message =
      (payload && typeof payload === "object" && payload.message) ||
      error.message ||
      "网络请求失败";
    const normalized = new Error(message);
    normalized.status = error.response?.status;
    normalized.data = payload;
    return Promise.reject(normalized);
  },
);

export default http;
