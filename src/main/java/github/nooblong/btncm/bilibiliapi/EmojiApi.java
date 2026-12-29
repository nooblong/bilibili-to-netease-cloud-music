package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 移植自 bilibili_api.emoji
 */
public class EmojiApi {
    private static final String API_ALL = "https://api.bilibili.com/x/emote/setting/panel";
    private static final String API_DETAIL = "https://api.bilibili.com/x/emote/package";

    private final BilibiliApi api;

    public EmojiApi(BilibiliApi api) {
        this.api = api;
    }

    /**
     * 对应 get_all_emoji()
     */
    public JsonNode getAllEmoji(Credential credential) {
        Credential cred = credential != null ? credential : new Credential();
        cred.raiseForNoSessdata();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("business", "reply");
        return api.getData(API_ALL, params, cred, false, false, true, false);
    }

    /**
     * 对应 get_emoji_detail(id)
     */
    public JsonNode getEmojiDetail(String emojiId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("ids", emojiId);
        params.put("business", "reply");
        return api.getData(API_DETAIL, params, new Credential(), false, false, false, false);
    }
}
