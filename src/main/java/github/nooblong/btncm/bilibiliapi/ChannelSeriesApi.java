package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 移植自 bilibili_api.channel_series.ChannelSeries
 */
public class ChannelSeriesApi {
    private static final String API_SERIES_INFO = "https://api.bilibili.com/x/series/series";
    private static final String API_SEASON_INFO = "https://api.bilibili.com/x/space/fav/season/list";
    private static final String API_SEASON_VIDEOS = "https://api.bilibili.com/x/polymer/web-space/seasons_archives_list";
    private static final String API_SERIES_VIDEOS = "https://api.bilibili.com/x/series/archives";

    private final BilibiliApi api;

    public ChannelSeriesApi(BilibiliApi api) {
        this.api = api;
    }

    /**
     * 对应 ChannelSeries.get_meta()
     *
     * @param type 1 = 新版合集（SEASON），0 = 旧版列表（SERIES）
     */
    public JsonNode getMeta(int type, String id, Credential credential) {
        if (type == 1) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("season_id", id);
            JsonNode data = api.getData(API_SEASON_INFO, params, new Credential(), false, false, false, false);
            JsonNode meta = data.path("info");
            if (!meta.isObject()) {
                throw new BilibiliApiException(-1, "获取合集信息失败: " + data);
            }
            meta = meta.deepCopy();
            JsonNode midNode = meta.path("upper").path("mid");
            if (meta instanceof com.fasterxml.jackson.databind.node.ObjectNode metaObj) {
                metaObj.set("mid", midNode);
            }
            return meta;
        } else {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("series_id", id);
            JsonNode data = api.getData(API_SERIES_INFO, params, new Credential(), false, false, false, false);
            JsonNode meta = data.path("meta");
            if (!meta.isObject()) {
                throw new BilibiliApiException(-1, "获取合集信息失败: " + data);
            }
            return meta.deepCopy();
        }
    }

    /**
     * 对应 ChannelSeries.get_videos()
     *
     * @param type        1 = 新版合集（SEASON），0 = 旧版列表（SERIES）
     * @param changeOrder 是否升序（ChannelOrder.CHANGE）
     */
    public JsonNode getVideos(int type, String id, int ps, int pn, boolean changeOrder, Credential credential) {
        JsonNode meta = getMeta(type, id, credential);
        String uid = meta.path("mid").asText();
        if (type == 1) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("mid", uid);
            params.put("season_id", id);
            params.put("sort_reverse", changeOrder ? "true" : "false");
            params.put("page_num", pn);
            params.put("page_size", ps);
            return api.getData(API_SEASON_VIDEOS, params, credential, true, false, false, false);
        } else {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("mid", uid);
            params.put("series_id", id);
            params.put("pn", pn);
            params.put("ps", ps);
            params.put("sort", changeOrder ? "asc" : "desc");
            return api.getData(API_SERIES_VIDEOS, params, credential, true, false, false, false);
        }
    }
}
