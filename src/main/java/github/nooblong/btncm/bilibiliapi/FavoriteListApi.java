package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 移植自 bilibili_api.favorite_list
 */
public class FavoriteListApi {
    private static final String API_LIST_LIST = "https://api.bilibili.com/x/v3/fav/folder/created/list-all";
    private static final String API_LIST_CONTENT = "https://api.bilibili.com/x/v3/fav/resource/list";

    private final BilibiliApi api;

    public FavoriteListApi(BilibiliApi api) {
        this.api = api;
    }

    /**
     * 对应 get_video_favorite_list(uid)
     */
    public JsonNode getVideoFavoriteList(String uid, Credential credential) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("up_mid", uid);
        params.put("type", 2);
        params.put("web_location", "333.1387");
        return api.getData(API_LIST_LIST, params, credential, false, false, false, false);
    }

    /**
     * 对应 get_video_favorite_list_content(media_id, page)
     */
    public JsonNode getVideoFavoriteListContent(String mediaId, int page, Credential credential) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("media_id", mediaId);
        params.put("pn", page);
        params.put("ps", 20);
        params.put("order", "mtime");
        params.put("tid", 0);
        params.put("type", 0);
        params.put("platform", "web");
        params.put("web_location", "333.1387");
        return api.getData(API_LIST_CONTENT, params, credential, false, false, false, false);
    }
}
