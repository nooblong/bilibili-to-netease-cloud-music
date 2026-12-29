# b站视频一键转网易云播客后端

## 前端集成

前端构建产物由 UI 仓库的 `npm run build` 自动同步到 `src/main/resources/static`，Spring Boot 直接托管页面：

- 所有 `@RestController` 接口统一挂在 `/api` 前缀下（见 `MvcConfig#configurePathMatch`），前端 axios 的 `baseURL` 即 `/api`。
- `SpaForwardFilter` 将非接口、无扩展名的页面请求转发到 `index.html`，支持 vue-router history 模式刷新/直达。
- 重新构建前端：在 `ui` 目录执行 `npm run build`（自动同步到 `src/main/resources/static`，可用 `SPRING_STATIC_DIR` 覆盖目标目录），然后重新打包/启动后端。
- 部署后访问 `http://<后端地址>:<端口>/` 即可打开管理台；也可以移除 `docker-compose.yml` 中的 `ui` 服务，直接把后端的 `8081:8080` 改为 `80:8080`。

如何启动(docker-compose):

1. 找到根目录下的docker-compose.yml
2. 修改7-10、56-59行的敏感信息
3. 运行docker compose up -d
4. 浏览器进入localhost

![img.png](img/img1.png)

![img.png](img/img2.png)

![img.png](img/img3.png)

![img.png](img/img4.png)

![img.png](img/img5.png)

![img.png](img/img6.png)

![img.png](img/img7.png)

![img.png](img/img8.png)



