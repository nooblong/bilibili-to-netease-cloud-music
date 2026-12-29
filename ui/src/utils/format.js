export function replaceImageUrl(url) {
  if (!url) return "";
  return String(url).replace(
    /^(http)s*(:\/\/)/,
    "https://images.weserv.nl/?url=",
  );
}

export function replaceGifUrl(url) {
  if (!url) return "";
  return `${replaceImageUrl(url)}&output=gif&n=-1`;
}

/**
 * 从输入文本中提取 bvid 或链接。
 * 支持：BVxxxx、https://www.bilibili.com/video/BVxxxx、b23.tv/xxxx 等。
 */
export function extractUrl(text) {
  const value = String(text ?? "").trim();
  if (!value) return "";

  if (/^BV[0-9A-Za-z]+$/i.test(value)) return value;

  const httpMatch = value.match(/https?:\/\/[^\s]+/i);
  if (httpMatch) return httpMatch[0];

  const bareMatch = value.match(
    /(?:www\.)?(?:bilibili\.com\/video\/[^\s]+|b23\.tv\/[^\s]+)/i,
  );
  if (bareMatch) return `https://${bareMatch[0]}`;

  const bvMatch = value.match(/BV[0-9A-Za-z]+/);
  return bvMatch ? bvMatch[0] : "";
}

export function formatDate(date = new Date()) {
  const pad = (num) => String(num).padStart(2, "0");
  const year = date.getFullYear();
  const month = pad(date.getMonth() + 1);
  const day = pad(date.getDate());
  const hours = pad(date.getHours());
  const minutes = pad(date.getMinutes());
  const seconds = pad(date.getSeconds());
  return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`;
}

export function toQueryString(value) {
  if (Array.isArray(value)) return value[0] == null ? "" : String(value[0]);
  return value == null ? "" : String(value);
}

export function normalizeLog(data) {
  if (data == null) return "";
  if (Array.isArray(data)) {
    return data
      .map((item) =>
        typeof item === "string" ? item : JSON.stringify(item, null, 2),
      )
      .join("\n");
  }
  if (typeof data === "string") return data;
  return JSON.stringify(data, null, 2);
}

export function displayValue(value) {
  return value === null || value === undefined || value === "" ? "-" : value;
}
