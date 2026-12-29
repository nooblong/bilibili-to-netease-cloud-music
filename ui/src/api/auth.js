import http from "./http";

export const login = (data) => http.post("/login", data);

export const register = (data) => http.post("/register", data);
