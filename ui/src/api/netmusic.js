import http from "./http";

export const getNetmusicLoginStatus = () => http.get("/netmusic/loginStatus");

export const setNetmusicCookie = (data) =>
  http.post("/netmusic/setNetCookie", data);
