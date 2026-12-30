import http from "./http";

export const getSysInfo = () => http.get("/sys/sysInfo");

export const recordVisit = () => http.get("/sys/log");

export const getQueueInfo = (params) => http.get("/sys/queueInfo", { params });

export const refreshAll = () => http.get("/sys/refreshAll");

export const generateOrder = () => http.get("/sys/generateOrder");

export const listMyUsers = () => http.get("/sys/listMyUser");

export const changeUsername = (data) => http.post("/sys/changeUsername", data);

export const changePassword = (data) => http.post("/sys/changePassword", data);

export const deleteMyUser = () => http.get("/sys/deleteMyUser");
