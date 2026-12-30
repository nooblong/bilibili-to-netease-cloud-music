import http from "./http";

export const getNetmusicLoginStatus = () => http.get("/netmusic/loginStatus");

export const setNetmusicCookie = (data) =>
  http.post("/netmusic/setNetCookie", data);

export const getNetmusicQrCode = () => http.get("/netmusic/getQrCode");

export const checkNetmusicQr = (params) =>
  http.get("/netmusic/checkQrCode", { params });

export const getNetmusicCookieExpire = () =>
  http.get("/netmusic/getCookieExpire");

export const refreshNetmusicCookie = () =>
  http.post("/netmusic/refreshCookie");
