import http from "./http";

// 我的播客
export const listVoicelists = (params) =>
  http.get("/upload/listVoicelist", { params });

export const refreshVoicelists = () => http.get("/upload/refreshVoiceList");

// 上传任务
export const listUploads = (params) => http.get("/upload", { params });

export const createUpload = (data) => http.post("/upload", data);

export const restartUpload = (id) =>
  http.get("/upload/restartJob", { params: { id } });

export const deleteAllWait = () => http.get("/upload/delAllWait");

export const getUploadLog = (id) =>
  http.get("/upload/getLog", { params: { id } });

// 订阅
export const listSubscribes = (params) => http.get("/subscribe", { params });

export const getSubscribe = (id) => http.get(`/subscribe/${id}`);

export const createSubscribe = (data) => http.post("/subscribe", data);

export const updateSubscribe = (id, data) => http.put(`/subscribe/${id}`, data);

export const deleteSubscribe = (id) => http.delete(`/subscribe/${id}`);

export const testSubscribe = (subscribeId) =>
  http.get("/subscribe/test", { params: { subscribeId } });

export const getSubscribeLog = (id) =>
  http.get("/subscribe/getLog", { params: { id } });

export const checkMyUpJob = (voicelistId) =>
  http.get("/subscribe/checkMyUpJob", { params: { voicelistId } });
