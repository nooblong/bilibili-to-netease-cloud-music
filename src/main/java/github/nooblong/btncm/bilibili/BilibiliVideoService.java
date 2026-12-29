package github.nooblong.btncm.bilibili;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.bilibiliapi.BilibiliApiClient;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.config.AppProperties;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.enums.AudioQualityEnum;
import github.nooblong.btncm.enums.UploadStatusTypeEnum;
import github.nooblong.btncm.enums.VideoQualityEnum;
import github.nooblong.btncm.exception.BusinessException;
import github.nooblong.btncm.utils.MultiDownload;
import github.nooblong.btncm.utils.OkUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okio.BufferedSink;
import okio.Okio;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * B 站视频解析、下载链接获取与下载相关能力。
 */
@Slf4j
@Service
public class BilibiliVideoService {

    private final BilibiliApiClient apiClient;
    private final BilibiliCredentialManager credentialManager;
    private final AppProperties appProperties;
    private final OkHttpClient okHttpClient;

    public BilibiliVideoService(BilibiliApiClient apiClient,
                                BilibiliCredentialManager credentialManager,
                                AppProperties appProperties) {
        this.apiClient = apiClient;
        this.credentialManager = credentialManager;
        this.appProperties = appProperties;
        this.okHttpClient = new OkHttpClient.Builder().build();
    }

    private ObjectNode wrap(JsonNode data) {
        return apiClient.getApi().wrapResult(data);
    }

    /**
     * 根据 bvid 或链接获取完整视频信息
     */
    public BilibiliFullVideo getFullVideoByBvidOrUrl(String bvid) {
        SimpleVideoInfo byUrl = getSimpleVideoInfoByBvidOrUrl(bvid);
        return getFullVideoBySimpleVideo(byUrl);
    }

    /**
     * 获取完整的视频信息（自动使用当前可用凭据，无凭据时匿名请求）
     */
    public BilibiliFullVideo getFullVideoBySimpleVideo(SimpleVideoInfo video) {
        return getFullVideoBySimpleVideo(video, credentialManager.currentOrAnonymous());
    }

    /**
     * 获取完整的视频信息
     */
    public BilibiliFullVideo getFullVideoBySimpleVideo(SimpleVideoInfo video, Credential credential) {
        if (video == null || StrUtil.isBlank(video.getBvid())) {
            throw new BusinessException("bvid为空");
        }
        if (!video.getBvid().toLowerCase().startsWith("bv")) {
            throw new BusinessException("不是bv开头");
        }
        JsonNode data;
        try {
            // 与原逻辑一致：先匿名请求，失败后再带凭据重试
            data = apiClient.video().getInfo(video.getBvid(), new Credential());
        } catch (Exception e) {
            if (credential != null && credential.hasSessdata()) {
                data = apiClient.video().getInfo(video.getBvid(), credential);
            } else {
                throw e;
            }
        }
        JsonNode response = wrap(data);
        if (response == null || response.path("code").asInt() != 0) {
            throw new BusinessException("请求视频信息错误");
        }
        BilibiliFullVideo bilibiliFullVideo = new BilibiliFullVideo();
        bilibiliFullVideo.setVideoInfo(response);
        bilibiliFullVideo.setSelectCid(video.getCid());
        return bilibiliFullVideo;
    }

    /**
     * 解析前端传来的 url 或 bvid
     */
    public SimpleVideoInfo getSimpleVideoInfoByBvidOrUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new BusinessException("未知的输入");
        }
        if (url.startsWith("http") || url.startsWith("www.") || url.startsWith("b23.tv") || url.startsWith("bilibili")) {
            String bvid;
            if (!url.startsWith("http")) {
                url = "https://" + url;
            }
            HttpUrl parse = HttpUrl.parse(url);
            if (parse == null) {
                throw new BusinessException("错误url");
            }
            String topPrivateDomain = parse.topPrivateDomain();
            if (topPrivateDomain == null) {
                throw new BusinessException("错误url");
            }
            if (topPrivateDomain.equals("b23.tv")) {
                Request request = new Request.Builder().url(url).header(HttpHeaders.USER_AGENT, OkUtil.WEAPI_AGENT).get().build();
                try (Response response = okHttpClient.newCall(request).execute()) {
                    HttpUrl httpUrl = response.request().url();
                    String topPrivateDomain1 = httpUrl.topPrivateDomain();
                    if (topPrivateDomain1 == null || !topPrivateDomain1.equals("bilibili.com")) {
                        throw new BusinessException("解析错误");
                    }
                    String s = httpUrl.pathSegments().get(1);
                    if (s == null || !s.toUpperCase().startsWith("BV")) {
                        throw new BusinessException("解析错误");
                    }
                    bvid = s;
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            } else if (topPrivateDomain.equals("bilibili.com")) {
                String s = parse.pathSegments().get(1);
                if (s == null || !s.toUpperCase().startsWith("BV")) {
                    throw new BusinessException("解析错误");
                }
                bvid = s;
            } else {
                throw new BusinessException("错误url");
            }
            return new SimpleVideoInfo().setBvid(bvid);
        } else if (url.toLowerCase().startsWith("bv")) {
            return new SimpleVideoInfo().setBvid(url);
        } else {
            throw new BusinessException("未知的输入");
        }
    }

    /**
     * 自动判断最优音频下载链接
     */
    public Map<String, String> getM4aBest(String bvid, String cid) {
        Map<String, String> result = new HashMap<>();
        JsonNode response = wrap(apiClient.video().detectDash(bvid, cid, 0, credentialManager.currentOrAnonymous(), false));
        ensureDashResponse(response);
        ArrayNode urls = (ArrayNode) response.get("data");
        for (JsonNode node : urls) {
            if (node == null || node.isNull()) {
                continue;
            }
            if (node.has("audio_quality")) {
                int audioQuality = node.get("audio_quality").asInt();
                AudioQualityEnum audioQualityEnum = AudioQualityEnum.codeMap.get(audioQuality);
                if (audioQualityEnum != null) {
                    result.put("quality", audioQualityEnum.toString());
                    result.put("ext", audioQualityEnum.getExt());
                    result.put("url", node.get("url").asText());
                }
            }
        }
        return result;
    }

    /**
     * 自动判断最优视频下载链接，h5 为 true 时可直接打开播放
     */
    public Map<String, String> getMp4Best(String bvid, String cid, boolean h5) {
        Map<String, String> result = new HashMap<>();
        Credential credential = h5 ? new Credential() : credentialManager.currentOrAnonymous();
        JsonNode response = wrap(apiClient.video().detectDash(bvid, cid, 0, credential, h5));
        ensureDashResponse(response);
        ArrayNode urls = (ArrayNode) response.get("data");
        for (JsonNode node : urls) {
            if (node == null || node.isNull()) {
                continue;
            }
            if (h5 && node.has("url")) {
                result.put("url", node.get("url").asText());
            }
            if (node.has("video_quality")) {
                int videoQuality = node.get("video_quality").asInt();
                VideoQualityEnum videoQualityEnum = VideoQualityEnum.codeMap.get(videoQuality);
                if (videoQualityEnum != null) {
                    result.put("quality", videoQualityEnum.toString());
                    result.put("ext", videoQualityEnum.getExt());
                    result.put("url", node.get("url").asText());
                }
            }
        }
        return result;
    }

    /**
     * 自动判断最优 flv 下载链接
     */
    public Map<String, String> getFlvBest(String bvid, String cid) {
        Map<String, String> result = new HashMap<>();
        JsonNode response = wrap(apiClient.video().detectFlv(bvid, cid, 0, credentialManager.currentOrAnonymous(), false));
        ensureDashResponse(response);
        ArrayNode urls = (ArrayNode) response.get("data");
        for (JsonNode node : urls) {
            if (node == null || node.isNull()) {
                continue;
            }
            result.put("quality", "flv-unknown");
            result.put("ext", "flv");
            result.put("url", node.get("url").asText());
        }
        return result;
    }

    private void ensureDashResponse(JsonNode response) {
        if (response == null || response.path("code").asInt() == -1) {
            throw new BusinessException("获取不到下载链接0");
        }
        if (!(response.get("data") instanceof ArrayNode)) {
            throw new BusinessException("获取不到下载链接0");
        }
    }

    private JsonNode fetchDownloadUrlData(String bvid, String cid, Credential credential) {
        return apiClient.video().getDownloadUrl(bvid, cid, 0, credential, false);
    }

    /**
     * 根据完整视频信息获取音频下载链接
     */
    public List<String> getAudioUrl(BilibiliFullVideo bilibiliFullVideo, SysUser user) throws UploadFailException {
        Credential credential = credentialManager.currentOrAnonymous();
        JsonNode response;
        ArrayNode audios;
        try {
            JsonNode data = fetchDownloadUrlData(bilibiliFullVideo.getBvid(), bilibiliFullVideo.getCid(), credential);
            response = wrap(data);
            overLengthLimit(response.get("data"), user);
            audios = extractAudios(response);
        } catch (UploadFailException uploadFailException) {
            throw uploadFailException;
        } catch (Exception e) {
            log.error("获取下载链接失败，重试一次: ", e);
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            JsonNode data2 = fetchDownloadUrlData(bilibiliFullVideo.getBvid(), bilibiliFullVideo.getCid(), credential);
            response = wrap(data2);
            overLengthLimit(response.get("data"), user);
            audios = extractAudios(response);
        }
        List<String> urls = new ArrayList<>();
        for (JsonNode audio : AudioUrlSelector.selectBestAudios(audios)) {
            String baseUrl = audio.path("base_url").asText();
            if (StrUtil.isNotBlank(baseUrl)) {
                urls.add(baseUrl);
            }
            addBackupUrls(urls, audio);
        }
        if (urls.isEmpty()) {
            throw new BusinessException("获取不到下载链接2");
        }
        log.info("下载链接: {}", urls);
        return urls;
    }

    private ArrayNode extractAudios(JsonNode response) {
        if (response == null) {
            throw new BusinessException("获取不到下载链接1");
        }
        JsonNode dash = response.path("data").path("dash");
        if (!dash.isObject()) {
            throw new BusinessException("获取不到下载链接1");
        }
        JsonNode audio = dash.path("audio");
        if (!(audio instanceof ArrayNode arrayNode) || arrayNode.isEmpty()) {
            throw new BusinessException("获取不到下载链接1");
        }
        return arrayNode;
    }

    private void addBackupUrls(List<String> urls, JsonNode audio) {
        JsonNode backup = audio.get("backup_url");
        if (backup == null || backup.isNull()) {
            return;
        }
        if (backup.isArray()) {
            for (JsonNode backupUrl : backup) {
                String u = backupUrl.asText();
                if (StrUtil.isNotBlank(u)) {
                    urls.add(u);
                }
            }
        } else {
            String u = backup.asText();
            if (StrUtil.isNotBlank(u)) {
                urls.add(u);
            }
        }
    }

    /**
     * 获取视频音频直链（首选音质）
     */
    public String getAudioUrlSimple(String bvid, String cid) {
        JsonNode data = fetchDownloadUrlData(bvid, cid, credentialManager.currentOrAnonymous());
        JsonNode response = wrap(data);
        if (response == null || response.path("code").asInt() == -1) {
            throw new BusinessException("获取不到下载链接0");
        }
        ArrayNode audios = extractAudios(response);
        String url = "";
        for (JsonNode audio : AudioUrlSelector.selectBestAudios(audios)) {
            url = audio.path("base_url").asText();
        }
        if (StrUtil.isBlank(url)) {
            throw new BusinessException("获取不到下载链接2");
        }
        log.info("下载链接: {}", url);
        return url;
    }

    /**
     * 判断视频长度
     */
    private void overLengthLimit(JsonNode data, SysUser user) throws UploadFailException {
        if (data == null) {
            throw new BusinessException("获取不到下载链接1");
        }
        int timelength = data.get("timelength").asInt();
        if ((timelength / 1000 / 60 / 60) > 2 && user != null && user.expired()) {
            log.error("需要VIP解锁超长视频上传");
            throw new UploadFailException(UploadStatusTypeEnum.OVER_DURATION);
        }
    }

    /**
     * 下载音频
     */
    public Path downloadFile(BilibiliFullVideo video, SysUser user) throws Exception {
        List<String> audioUrl = getAudioUrl(video, user);
        if (audioUrl.isEmpty()) {
            throw new RuntimeException("audioUrl为空");
        }
        String fileName = video.getBvid();
        Path path = appProperties.getTmpFolder();
        return doDownloadMulti(path.toString(), fileName, audioUrl, video.getBvid());
    }

    /**
     * 下载并尝试备用链接
     */
    private Path doDownloadMulti(String path, String fileName,
                                 List<String> audioUrl, String bvid) throws Exception {
        File downloadedFile = new File(path, fileName + "-" + UUID.randomUUID().toString().substring(0, 8));
        String referer = "https://bilibili.com/" + bvid;
        try {
            MultiDownload.downloadWithRange(audioUrl.get(0), downloadedFile, 1024 * 512, referer);
        } catch (Exception e) {
            log.error("下载视频失败: ", e);
            if (audioUrl.size() > 1) {
                log.info("尝试备用链接: {}", audioUrl.get(1));
                try {
                    MultiDownload.downloadWithRange(audioUrl.get(1), downloadedFile, 1024 * 512, referer);
                } catch (Exception e1) {
                    throw new RuntimeException("备用链接失效");
                }
            }
        }
        return downloadedFile.toPath();
    }

    /**
     * 下载视频封面
     */
    public Path downloadCover(BilibiliFullVideo video) throws RuntimeException {
        String url = video.getVideoInfo().get("data").get("pic").asText();
        Map<String, String> headers = new HashMap<>();
        Request request = OkUtil.get(url, Collections.emptyMap(), headers);
        try (Response response = okHttpClient.newCall(request).execute()) {
            if (response.body() == null) {
                throw new BusinessException("下载封面失败");
            }
            log.info("封面文件大小: {}K", response.body().contentLength() / 1024);
            String fileName = video.getBvid() + "." + "jpg";
            Path path = appProperties.getTmpFolder();
            File downloadedFile = new File(path.toFile(), fileName);
            BufferedSink sink = Okio.buffer(Okio.sink(downloadedFile));
            sink.writeAll(response.body().source());
            sink.close();
            return downloadedFile.toPath();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 获取多 p 视频合集并解析为 SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getPartVideosFromBilibili(String bvid) {
        SimpleVideoInfo video = getSimpleVideoInfoByBvidOrUrl(bvid);
        BilibiliFullVideo bilibiliFullVideo = getFullVideoBySimpleVideo(video);
        List<SimpleVideoInfo> data = new ArrayList<>();
        bilibiliFullVideo.getPartVideos().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(jsonNode.get("duration").asInt())
                    .setBvid(bvid)
                    .setCid(jsonNode.get("cid").asText())
                    .setPartName(jsonNode.get("part").asText())
                    .setTitle(bilibiliFullVideo.getTitle());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(data.size());
        return result;
    }
}
