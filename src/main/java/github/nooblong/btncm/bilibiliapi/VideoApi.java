package github.nooblong.btncm.bilibiliapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 移植自 bilibili_api.video.Video 与 VideoDownloadURLDataDetecter
 */
public class VideoApi {
    private static final String API_INFO = "https://api.bilibili.com/x/web-interface/view";
    private static final String API_PLAYURL = "https://api.bilibili.com/x/player/wbi/playurl";

    private static final Set<Integer> VIDEO_QUALITIES = Set.of(16, 32, 64, 80, 100, 112, 116, 120, 125, 126, 127);
    private static final Set<Integer> AUDIO_QUALITIES = Set.of(30216, 30232, 30251, 30255, 30280);
    private static final int HDR = 125;
    private static final int DOLBY = 126;

    private final BilibiliApi api;
    private final ObjectMapper objectMapper;

    public VideoApi(BilibiliApi api) {
        this.api = api;
        this.objectMapper = api.getObjectMapper();
    }

    /**
     * 对应 Video.get_info()
     */
    public JsonNode getInfo(String bvid, Credential credential) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("bvid", bvid);
        try {
            params.put("aid", AidBvidConverter.bvid2aid(bvid));
        } catch (Exception ignored) {
            // 非法 bvid 时只传 bvid，由接口返回错误
        }
        return api.getData(API_INFO, params, credential, false, false, false, false);
    }

    /**
     * 对应 Video.get_download_url()
     */
    public JsonNode getDownloadUrl(String bvid, String cid, int pageIndex, Credential credential, boolean html5) {
        return fetchPlayUrl(bvid, cid, pageIndex, credential, html5, 4048);
    }

    /**
     * 对应 Video.get_download_flv_url()
     */
    public JsonNode getDownloadFlvUrl(String bvid, String cid, int pageIndex, Credential credential, boolean html5) {
        return fetchPlayUrl(bvid, cid, pageIndex, credential, html5, 0);
    }

    private JsonNode fetchPlayUrl(String bvid, String cid, int pageIndex, Credential credential,
                                  boolean html5, int fnval) {
        String resolvedCid = resolveCid(bvid, cid, pageIndex, credential);
        long aid;
        try {
            aid = AidBvidConverter.bvid2aid(bvid);
        } catch (Exception e) {
            aid = 0;
        }
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("qn", "127");
        params.put("fnval", fnval);
        params.put("fnver", 0);
        params.put("fourk", 1);
        params.put("gaia_source", "pre-load");
        params.put("isGaiaAvoided", "true");
        params.put("avid", aid);
        params.put("bvid", bvid);
        params.put("cid", resolvedCid);
        params.put("from_client", "BROWSER");
        params.put("web_location", 1315873);
        if (html5) {
            params.put("platform", "html5");
            params.put("high_quality", "1");
        }
        return api.getData(API_PLAYURL, params, credential, true, false, false, false);
    }

    private String resolveCid(String bvid, String cid, int pageIndex, Credential credential) {
        if (cid != null && !cid.isBlank()) {
            return cid;
        }
        JsonNode info = getInfo(bvid, credential);
        JsonNode pages = info.path("pages");
        int index = pageIndex < 0 ? 0 : pageIndex;
        if (!pages.isArray() || index >= pages.size()) {
            throw new BilibiliApiException(-1, "不存在该分 p。");
        }
        return pages.get(index).path("cid").asText();
    }

    /**
     * 对应 Video.detect_dash()
     * 返回 [VideoStreamDownloadURL, AudioStreamDownloadURL] 或 [FLV/MP4StreamDownloadURL]
     */
    public ArrayNode detectDash(String bvid, String cid, int pageIndex, Credential credential, boolean html5) {
        JsonNode data = getDownloadUrl(bvid, cid, pageIndex, credential, html5);
        return detectBestStreams(data);
    }

    /**
     * 对应 Video.detect_flv()
     */
    public ArrayNode detectFlv(String bvid, String cid, int pageIndex, Credential credential, boolean html5) {
        JsonNode data = getDownloadFlvUrl(bvid, cid, pageIndex, credential, html5);
        return detectBestStreams(data);
    }

    private ArrayNode detectBestStreams(JsonNode rawData) {
        JsonNode data = rawData;
        if (data.has("video_info") && data.get("video_info").isObject() && data.get("video_info").size() > 0) {
            data = data.get("video_info");
        }
        if (data.has("durl")) {
            ArrayNode result = objectMapper.createArrayNode();
            ObjectNode stream = objectMapper.createObjectNode();
            stream.put("url", data.path("durl").path(0).path("url").asText());
            result.add(stream);
            return result;
        }
        List<ObjectNode> streams = detect(data);
        ObjectNode video = null;
        ObjectNode audio = null;
        for (ObjectNode stream : streams) {
            if (stream.has("video_quality") && video == null) {
                video = stream;
            }
            if (stream.has("audio_quality") && audio == null) {
                audio = stream;
            }
        }
        ArrayNode result = objectMapper.createArrayNode();
        result.add(video == null ? NullNode.getInstance() : video);
        result.add(audio == null ? NullNode.getInstance() : audio);
        return result;
    }

    private List<ObjectNode> detect(JsonNode data) {
        List<ObjectNode> streams = new ArrayList<>();
        JsonNode dash = data.path("dash");
        JsonNode videos = dash.path("video");
        if (videos.isArray()) {
            for (JsonNode videoData : videos) {
                String url = firstNonEmpty(videoData, "baseUrl", "base_url");
                int quality = videoData.path("id").asInt();
                if (!VIDEO_QUALITIES.contains(quality)) {
                    continue;
                }
                // 默认参数下 no_hdr=false、no_dolby_video=false、accepted_qualities 为全部、codecs 为全部
                if (quality == HDR || quality == DOLBY) {
                    // HDR / 杜比默认允许
                }
                String codecs = videoData.path("codecs").asText("");
                String codec = null;
                if (codecs.contains("hev")) {
                    codec = "hev";
                }
                if (codecs.contains("avc")) {
                    codec = "avc";
                }
                if (codecs.contains("av01")) {
                    codec = "av01";
                }
                ObjectNode stream = objectMapper.createObjectNode();
                stream.put("url", url);
                stream.put("video_quality", quality);
                if (codec == null) {
                    stream.putNull("video_codecs");
                } else {
                    stream.put("video_codecs", codec);
                }
                streams.add(stream);
            }
        }
        JsonNode audios = dash.path("audio");
        if (audios.isArray()) {
            for (JsonNode audioData : audios) {
                int quality = audioData.path("id").asInt();
                if (!AUDIO_QUALITIES.contains(quality)) {
                    continue;
                }
                ObjectNode stream = objectMapper.createObjectNode();
                stream.put("url", firstNonEmpty(audioData, "baseUrl", "base_url"));
                stream.put("audio_quality", quality);
                streams.add(stream);
            }
        }
        JsonNode flac = dash.path("flac");
        if (flac.isObject()) {
            JsonNode flacAudio = flac.path("audio");
            if (flacAudio.isObject() && !flacAudio.isEmpty()) {
                int quality = flacAudio.path("id").asInt();
                if (AUDIO_QUALITIES.contains(quality)) {
                    ObjectNode stream = objectMapper.createObjectNode();
                    stream.put("url", flacAudio.path("base_url").asText());
                    stream.put("audio_quality", quality);
                    streams.add(stream);
                }
            }
        }
        JsonNode dolby = dash.path("dolby");
        if (dolby.isObject()) {
            JsonNode dolbyAudio = dolby.path("audio");
            if (dolbyAudio.isArray() && dolbyAudio.size() > 0) {
                JsonNode audioData = dolbyAudio.get(0);
                int quality = audioData.path("id").asInt();
                if (AUDIO_QUALITIES.contains(quality)) {
                    ObjectNode stream = objectMapper.createObjectNode();
                    stream.put("url", audioData.path("base_url").asText());
                    stream.put("audio_quality", quality);
                    streams.add(stream);
                }
            }
        }
        return streams;
    }

    private String firstNonEmpty(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.get(key);
            if (value != null && !value.isNull() && !value.asText().isEmpty()) {
                return value.asText();
            }
        }
        return "";
    }
}
