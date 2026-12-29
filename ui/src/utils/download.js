const DOWNLOAD_PROXY_ORIGIN = "https://dl.29922992.xyz/";

/**
 * 后端返回真实下载地址后，拼接代理下载链接。
 */
export function buildProxyDownloadUrl(remoteUrl, part, type) {
  const encodedUrl = encodeURIComponent(remoteUrl);
  const fileName = `${encodeURIComponent(part || "bilibili-media")}.${type}`;
  return `${DOWNLOAD_PROXY_ORIGIN}?url=${encodedUrl}&contentType=audio%2Fmp4&name=${fileName}`;
}

export function triggerBrowserDownload(url) {
  const link = document.createElement("a");
  link.href = url;
  link.download = "";
  document.body.appendChild(link);
  link.click();
  link.remove();
}

export async function copyToClipboard(text) {
  if (navigator.clipboard?.writeText) {
    await navigator.clipboard.writeText(String(text ?? ""));
    return;
  }
  const textarea = document.createElement("textarea");
  textarea.value = String(text ?? "");
  textarea.style.position = "fixed";
  textarea.style.opacity = "0";
  document.body.appendChild(textarea);
  textarea.select();
  document.execCommand("copy");
  textarea.remove();
}
