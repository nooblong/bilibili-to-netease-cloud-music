import http from "./http";

// 账号
export const getBiliSelfInfo = () => http.get("/bilibili/getSelfInfo");

export const getBiliQrCode = () => http.get("/bilibili/getQrBili");

export const checkBiliQr = (params) =>
  http.get("/bilibili/checkQrBili", { params });

export const setBiliCookies = (data) =>
  http.post("/bilibili/setBiliCookies", data);

export const getBiliCookieInfo = () => http.get("/bilibili/getCookieInfo");

export const getBiliCurrentCookieInfo = () =>
  http.get("/bilibili/getCurrentCookieInfo");

export const refreshBiliCookie = () => http.post("/bilibili/refreshCookie");

// 视频解析与下载
export const getVideoInfo = (bvid) =>
  http.get("/bilibili/getVideoInfo", { params: { bvid } });

export const downloadAll = (params) =>
  http.get("/bilibili/downloadAll", { params });

// 订阅来源解析
export const getUpUserInfo = (uid) =>
  http.get("/bilibili/getUserInfo", { params: { uid } });

export const getUpChannels = (upId) =>
  http.get("/bilibili/getUpChannels", { params: { upId } });

export const getFavoriteList = (uid) =>
  http.get("/bilibili/getFavoriteList", { params: { uid } });

// 表情包
export const getAllEmoji = () => http.get("/bilibili/allEmoji");

export const getEmojiDetail = (id) =>
  http.get("/bilibili/emojiDetail", { params: { id } });
