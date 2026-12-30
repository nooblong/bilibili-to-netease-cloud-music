package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 移植自 bilibili_api.user.User 中项目用到的接口
 */
public class UserApi {
    private static final String API_MY_INFO = "https://api.bilibili.com/x/space/myinfo";
    private static final String API_NAV = "https://api.bilibili.com/x/web-interface/nav";
    private static final String API_INFO = "https://api.bilibili.com/x/space/wbi/acc/info";
    private static final String API_VIDEOS = "https://api.bilibili.com/x/space/wbi/arc/search";
    private static final String API_CHANNEL_LIST = "https://api.bilibili.com/x/polymer/web-space/seasons_series_list";

    private final BilibiliApi api;
    private final WebIdFetcher webIdFetcher;
    private final ObjectMapper objectMapper;

    public UserApi(BilibiliApi api, WebIdFetcher webIdFetcher) {
        this.api = api;
        this.webIdFetcher = webIdFetcher;
        this.objectMapper = api.getObjectMapper();
    }

    /**
     * 对应 user.get_self_info()（/x/space/myinfo）
     */
    public JsonNode getSelfInfo(Credential credential) {
        Credential cred = credential != null ? credential : new Credential();
        cred.raiseForNoSessdata();
        return api.getData(API_MY_INFO, new LinkedHashMap<>(), cred, false, false, true, false);
    }

    /**
     * 获取导航栏账号信息（包含大会员状态、vipStatus、vip.due_date 等）
     */
    public JsonNode getNavInfo(Credential credential) {
        Credential cred = credential != null ? credential : new Credential();
        cred.raiseForNoSessdata();
        return api.getData(API_NAV, new LinkedHashMap<>(), cred, false, false, true, false);
    }

    /**
     * 对应 User.get_user_info()
     */
    public JsonNode getUserInfo(String uid, Credential credential) {
        String wWebid = webIdFetcher.getAccessId(uid, credential);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("mid", uid);
        if (wWebid != null && !wWebid.isEmpty()) {
            params.put("w_webid", wWebid);
        }
        return api.getData(API_INFO, params, credential, true, true, false, false);
    }

    /**
     * 对应 User.get_videos()
     */
    public JsonNode getVideos(String uid, int ps, int pn, String order, String keyword, Credential credential) {
        String wWebid = webIdFetcher.getAccessId(uid, credential);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("mid", uid);
        params.put("ps", ps);
        params.put("tid", 0);
        params.put("pn", pn);
        params.put("keyword", keyword == null ? "" : keyword);
        params.put("order", order);
        params.put("order_avoided", true);
        params.put("platform", "web");
        if (wWebid != null && !wWebid.isEmpty()) {
            params.put("w_webid", wWebid);
        }
        return api.getData(API_VIDEOS, params, credential, true, true, false, false);
    }

    /**
     * 对应 User.get_channels()，返回包含 id_、is_new、meta 的合集列表
     */
    public ArrayNode getChannels(String uid, Credential credential) {
        ArrayNode channels = objectMapper.createArrayNode();
        int pn = 1;
        JsonNode channelData = getChannelList(uid, pn, 20, credential);
        JsonNode itemsLists = channelData.path("items_lists");
        ArrayNode seasons = objectMapper.createArrayNode();
        ArrayNode series = objectMapper.createArrayNode();
        appendAll(seasons, itemsLists.path("seasons_list"));
        appendAll(series, itemsLists.path("series_list"));
        int total = itemsLists.path("page").path("total").asInt(0);
        int cur = itemsLists.path("page").path("page_size").asInt(20);
        int guard = 0;
        while (cur < total && guard++ < 1000) {
            pn++;
            JsonNode pageData = getChannelList(uid, pn, 20, credential);
            JsonNode pageItems = pageData.path("items_lists");
            appendAll(seasons, pageItems.path("seasons_list"));
            appendAll(series, pageItems.path("series_list"));
            int pageSize = pageItems.path("page").path("page_size").asInt(20);
            cur += pageSize <= 0 ? 20 : pageSize;
        }
        for (JsonNode item : seasons) {
            JsonNode meta = item.path("meta");
            ObjectNode channel = objectMapper.createObjectNode();
            channel.put("id_", meta.path("season_id").asLong());
            channel.put("is_new", 1);
            channel.set("meta", meta.deepCopy());
            channel.put("_ChannelSeries__uid", uid);
            channels.add(channel);
        }
        for (JsonNode item : series) {
            JsonNode meta = item.path("meta");
            ObjectNode channel = objectMapper.createObjectNode();
            channel.put("id_", meta.path("series_id").asLong());
            channel.put("is_new", 0);
            channel.set("meta", meta.deepCopy());
            channel.put("_ChannelSeries__uid", uid);
            channels.add(channel);
        }
        return channels;
    }

    private JsonNode getChannelList(String uid, int pn, int ps, Credential credential) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("mid", uid);
        params.put("page_num", pn);
        params.put("page_size", ps);
        return api.getData(API_CHANNEL_LIST, params, credential, true, false, false, false);
    }

    private void appendAll(ArrayNode target, JsonNode source) {
        if (source != null && source.isArray()) {
            source.forEach(node -> target.add(node.deepCopy()));
        }
    }
}
