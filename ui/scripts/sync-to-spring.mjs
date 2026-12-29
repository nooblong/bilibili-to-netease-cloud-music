import { cpSync, existsSync, mkdirSync, readdirSync, rmSync } from "node:fs";
import { dirname, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";

/**
 * 将 vite build 的 dist 产物同步到 Spring Boot 的静态资源目录。
 *
 * UI 位于后端仓库的 ui/ 目录下，默认目标：
 *   ../src/main/resources/static
 * 可通过环境变量 SPRING_STATIC_DIR 指定其他目录。
 */
const projectRoot = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const distDir = resolve(projectRoot, "dist");
const defaultTargetDir = resolve(projectRoot, "../src/main/resources/static");
const explicitTarget = process.env.SPRING_STATIC_DIR;
const targetDir = explicitTarget ? resolve(explicitTarget) : defaultTargetDir;

if (!existsSync(distDir)) {
  console.error(`[sync-to-spring] 未找到构建产物目录：${distDir}，请先执行 vite build`);
  process.exit(1);
}

mkdirSync(targetDir, { recursive: true });
// 清空旧产物，避免 hash 文件名变更后残留旧资源
for (const entry of readdirSync(targetDir)) {
  rmSync(resolve(targetDir, entry), { recursive: true, force: true });
}
cpSync(distDir, targetDir, { recursive: true });

console.log(
  `[sync-to-spring] 已同步前端产物：${relative(projectRoot, distDir) || "dist"} -> ${targetDir}`,
);
