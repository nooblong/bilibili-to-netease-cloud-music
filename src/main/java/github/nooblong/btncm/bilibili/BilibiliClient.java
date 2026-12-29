package github.nooblong.btncm.bilibili;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.bilibiliapi.BilibiliApiClient;
import github.nooblong.btncm.bilibiliapi.BilibiliApiException;
import github.nooblong.btncm.bilibiliapi.BilibiliHttpResponse;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.bilibiliapi.LoginApi;
import github.nooblong.btncm.entity.ExpiringCache;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.enums.*;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.CommonUtil;
import github.nooblong.btncm.utils.Constant;
import github.nooblong.btncm.service.UploadDetailService;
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
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * 处理bilibili-api相关
 * 已由 HTTP 调用 Python 服务改为直接调用 bilibiliapi 包中移植的 Java 实现
 */
@Slf4j
@Component
public class BilibiliClient {
    final OkHttpClient okHttpClient;
    final IUserService userService;
    final UploadDetailService uploadDetailService;
    final BilibiliApiClient apiClient = new BilibiliApiClient();

    /**
     * b站cookie缓存 30min
     */
    ExpiringCache<Map<String, String>> expiringCache = new ExpiringCache<>(30 * 60 * 1000, this::getBilibiliCookieFromDb);

    public BilibiliClient(IUserService userService,
                          UploadDetailService uploadDetailService) {
        this.userService = userService;
        this.uploadDetailService = uploadDetailService;
        this.okHttpClient = new OkHttpClient.Builder().build();
    }

    private Credential toCredential(Map<String, String> cred) {
        return Credential.fromMap(cred);
    }

    private ObjectNode wrap(JsonNode data) {
        return apiClient.getApi().wrapResult(data);
    }

    /**
     * 获取b站cookie
     */
    public Map<String, String> getBilibiliCookie() throws RuntimeException {
        log.debug("获取b站cookie");
        return expiringCache.get();
    }

    /**
     * 从数据库获取b站cookie
     */
    private Map<String, String> getBilibiliCookieFromDb() {
        log.debug("从数据库获取b站cookie");
        List<SysUser> list = Db.list(SysUser.class).stream().filter(user -> StrUtil.isNotBlank(user.getBiliCookies())).toList();
        if (list.isEmpty()) {
            throw new RuntimeException("没有b站cookie");
        }
        for (SysUser sysUser : list) {
            Map<String, String> userCredMap = userService.getBilibiliCookieMap(sysUser.getId());
            boolean login3 = isLogin(userCredMap);
            if (login3) {
                return userCredMap;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
        throw new RuntimeException("没有可用b站cookie");
    }

    /**
     * 根据bvid获取
     */
    public BilibiliFullVideo getFullVideoByBvidOrUrl(String bvid, Map<String, String> cred) {
        SimpleVideoInfo byUrl = getSimpleVideoInfoByBvidOrUrl(bvid);
        return getFullVideoBySimpleVideo(byUrl, cred);
    }

    /**
     * 获取完整的视频信息
     */
    public BilibiliFullVideo getFullVideoBySimpleVideo(SimpleVideoInfo video, Map<String, String> cred) {
        Assert.notNull(video.getBvid(), "bvid为空");
        Assert.isTrue(video.getBvid().toLowerCase().startsWith("bv"), "不是bv开头");
        JsonNode data;
        try {
            // 与原逻辑一致：先匿名请求，失败后再带凭据重试
            data = apiClient.video().getInfo(video.getBvid(), new Credential());
        } catch (Exception e) {
            if (cred != null && !cred.isEmpty()) {
                data = apiClient.video().getInfo(video.getBvid(), toCredential(cred));
            } else {
                throw e;
            }
        }
        JsonNode response = wrap(data);
        Assert.notNull(response, "请求视频信息错误");
        Assert.isTrue(response.get("code").asInt() == 0, "请求视频信息错误");
        BilibiliFullVideo bilibiliFullVideo = new BilibiliFullVideo();
        bilibiliFullVideo.setVideoInfo(response);
        bilibiliFullVideo.setSelectCid(video.getCid());
        return bilibiliFullVideo;
    }

    /**
     * 解析前端传来的url
     */
    public SimpleVideoInfo getSimpleVideoInfoByBvidOrUrl(String url) {
        if (url.startsWith("http") || url.startsWith("www.") || url.startsWith("b23.tv") || url.startsWith("bilibili")) {
            String bvid;
            if (!url.startsWith("http")) {
                url = "https://" + url;
            }
            HttpUrl parse = HttpUrl.parse(url);
            assert parse != null;
            String topPrivateDomain = parse.topPrivateDomain();
            assert topPrivateDomain != null;
            if (topPrivateDomain.equals("b23.tv")) {
                Request request = new Request.Builder().url(url).header(HttpHeaders.USER_AGENT, OkUtil.WEAPI_AGENT).get().build();
                try (Response response = okHttpClient.newCall(request).execute()) {
                    HttpUrl httpUrl = response.request().url();
                    String topPrivateDomain1 = httpUrl.topPrivateDomain();
                    assert topPrivateDomain1 != null;
                    Assert.isTrue(topPrivateDomain1.equals("bilibili.com"), "解析错误");
                    String s = httpUrl.pathSegments().get(1);
                    Assert.isTrue(s.toUpperCase().startsWith("BV"), "解析错误");
                    bvid = s;
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            } else if (topPrivateDomain.equals("bilibili.com")) {
                String s = parse.pathSegments().get(1);
                Assert.isTrue(s.toUpperCase().startsWith("BV"), "解析错误");
                bvid = s;
            } else {
                throw new RuntimeException("错误url");
            }
            return new SimpleVideoInfo().setBvid(bvid);
        } else if (url.toLowerCase().startsWith("bv")) {
            return new SimpleVideoInfo().setBvid(url);
        } else {
            throw new RuntimeException("未知的输入");
        }
    }

    /**
     * b站cookie是否有效
     */
    public boolean isLogin(Map<String, String> credMap) {
        try {
            apiClient.user().getSelfInfo(toCredential(credMap));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

//    ------------------------------Common Api----------------------------

    /**
     * 检查cookie是否需要刷新
     */
    public JsonNode checkRefresh(Map<String, String> cred) {
        boolean needRefresh = apiClient.credential().checkRefresh(toCredential(cred));
        return wrap(BooleanNode.valueOf(needRefresh));
    }

    /**
     * 刷新b站cookie
     */
    public JsonNode refresh(Map<String, String> cred) {
        return wrap(apiClient.credential().refresh(toCredential(cred)));
    }

    /**
     * 自动判断最优获取下载链接
     */
    public Map<String, String> getM4aBest(String bvid, String cid, Map<String, String> cred) {
        Map<String, String> result = new HashMap<>();
        JsonNode response = wrap(apiClient.video().detectDash(bvid, cid, 0, toCredential(cred), false));
        Assert.isTrue(response.get("code").asInt() != -1, "获取不到下载链接0");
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
     * 自动判断最优获取下载链接,h5为true时，可直接打开播放
     */
    public Map<String, String> getMp4Best(String bvid, String cid, Map<String, String> cred, boolean h5) {
        Map<String, String> result = new HashMap<>();
        Credential credential = h5 ? new Credential() : toCredential(cred);
        JsonNode response = wrap(apiClient.video().detectDash(bvid, cid, 0, credential, h5));
        Assert.isTrue(response.get("code").asInt() != -1, "获取不到下载链接0");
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
     * 自动判断最优获取下载链接
     */
    public Map<String, String> getFlvBest(String bvid, String cid, Map<String, String> cred) {
        Map<String, String> result = new HashMap<>();
        JsonNode response = wrap(apiClient.video().detectFlv(bvid, cid, 0, toCredential(cred), false));
        Assert.isTrue(response.get("code").asInt() != -1, "获取不到下载链接0");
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

    /**
     * 获取下载链接数据（对应 Video.get_download_url）
     */
    private JsonNode fetchDownloadUrlData(String bvid, String cid, Credential credential) {
        return apiClient.video().getDownloadUrl(bvid, cid, 0, credential, false);
    }

    /**
     * 根据完整视频信息获取音频下载链接
     */
    public List<String> getAudioUrl(BilibiliFullVideo bilibiliFullVideo, Map<String, String> cred, SysUser user) throws UploadFailException {
        Credential credential = toCredential(cred);
        JsonNode response;
        ArrayNode audios;
        try {
            JsonNode data = fetchDownloadUrlData(bilibiliFullVideo.getBvid(), bilibiliFullVideo.getCid(), credential);
            response = wrap(data);
            overLengthLimit(response.get("data"), user);
            audios = (ArrayNode) response.get("data").get("dash").get("audio");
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
            audios = (ArrayNode) response.get("data").get("dash").get("audio");
        }
        Assert.notNull(audios, "获取不到下载链接1");
        int max = 0;
        boolean hasHiRes = false;
        for (JsonNode audio : audios) {
            if (audio.get("id").asInt() > max) {
                max = audio.get("id").asInt();
            }
            if (audio.get("id").asInt() == AudioQualityEnum.HI_RES.getCode()) {
                hasHiRes = true;
            }
        }
        log.info("当前视频是否存在hi-res: {}", hasHiRes);
        Assert.isTrue(max != 0, "获取不到下载链接1");
        List<String> urls = new ArrayList<>();
        for (JsonNode audio : audios) {
            if (hasHiRes) {
                if (audio.get("id").asInt() == AudioQualityEnum.HI_RES.getCode()) {
                    urls.add(audio.get("base_url").asText());
                    addBackupUrls(urls, audio);
                }
            } else {
                if (audio.get("id").asInt() == max) {
                    urls.add(audio.get("base_url").asText());
                    addBackupUrls(urls, audio);
                }
            }
        }
        Assert.isTrue(!urls.isEmpty(), "获取不到下载链接2");
        log.info("下载链接: {}", urls);
        return urls;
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
     * 获取视频url简易
     */
    public String getAudioUrlSimple(String bvid, String cid, Map<String, String> cred) {
        JsonNode data = fetchDownloadUrlData(bvid, cid, toCredential(cred));
        JsonNode response = wrap(data);
        Assert.isTrue(response.get("code").asInt() != -1, "获取不到下载链接0");
        ArrayNode audios = (ArrayNode) response.get("data").get("dash").get("audio");
        int max = 0;
        boolean hasHiRes = false;
        for (JsonNode audio : audios) {
            if (audio.get("id").asInt() > max) {
                max = audio.get("id").asInt();
            }
            if (audio.get("id").asInt() == AudioQualityEnum.HI_RES.getCode()) {
                hasHiRes = true;
            }
        }
        log.info("当前视频是否存在hi-res: {}", hasHiRes);
        Assert.isTrue(max != 0, "获取不到下载链接1");
        String url = "";
        for (JsonNode audio : audios) {
            if (hasHiRes) {
                if (audio.get("id").asInt() == AudioQualityEnum.HI_RES.getCode()) {
                    url = audio.get("base_url").asText();
                }
            } else {
                if (audio.get("id").asInt() == max) {
                    url = audio.get("base_url").asText();
                }
            }
        }
        Assert.isTrue(StrUtil.isNotBlank(url), "获取不到下载链接2");
        log.info("下载链接: {}", url);
        return url;
    }

    /**
     * 判断视频长度
     */
    private void overLengthLimit(JsonNode data, SysUser user) throws UploadFailException {
        int timelength = data.get("timelength").asInt();
        if ((timelength / 1000 / 60 / 60) > 2 && user.expired()) {
            log.error("需要VIP解锁超长视频上传");
            throw new UploadFailException(UploadStatusTypeEnum.OVER_DURATION);
        }
    }

    /**
     * 获取用户收藏夹列表
     */
    public JsonNode getUserFavoriteList(String uid, Map<String, String> cred) {
        JsonNode response = wrap(apiClient.favoriteList().getVideoFavoriteList(uid, toCredential(cred)));
        Assert.isTrue(response.get("code").asInt() != -1, "获取用户收藏列表失败");
        return response;
    }

    /**
     * 下载音频
     */
    public Path downloadFile(BilibiliFullVideo video, Map<String, String> cred, SysUser user) throws Exception {
        List<String> audioUrl = getAudioUrl(video, cred, user);
        if (audioUrl.isEmpty()) {
            throw new RuntimeException("audioUrl为空");
        }
        String fileName = video.getBvid();
        Path path = Paths.get(Constant.TMP_FOLDER);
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
            Assert.notNull(response.body(), "下载封面失败");
            log.info("封面文件大小: {}K", response.body().contentLength() / 1024);
            String fileName = video.getBvid() + "." + "jpg";
            Path path = Paths.get(Constant.TMP_FOLDER);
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
     * 获取b站视频合集
     */
    public IteratorCollectionTotal getCollectionVideos(String collectionId, int ps, int pn,
                                                       CollectionVideoOrderEnum collectionVideoOrder,
                                                       Map<String, String> cred) {
        JsonNode data = apiClient.channelSeries().getVideos(1, collectionId, ps, pn,
                collectionVideoOrder == CollectionVideoOrderEnum.CHANGE, toCredential(cred));
        JsonNode response = wrap(data);
        Assert.notNull(response, "获取合集视频失败");
        return new IteratorCollectionTotal().setData((ArrayNode) response.get("data").get("archives"))
                .setTotalNum(response.get("data").get("page").get("total").asInt());
    }

    /**
     * 获取b站视频旧合集
     */
    public IteratorCollectionTotal getOldCollectionVideos(String collectionId, int ps, int pn,
                                                          CollectionVideoOrderEnum collectionVideoOrder, Map<String,
                    String> cred) {
        JsonNode data = apiClient.channelSeries().getVideos(0, collectionId, ps, pn,
                collectionVideoOrder == CollectionVideoOrderEnum.CHANGE, toCredential(cred));
        JsonNode response = wrap(data);
        Assert.notNull(response, "获取合集视频失败");
        return new IteratorCollectionTotal().setData((ArrayNode) response.get("data").get("archives"))
                .setTotalNum(response.get("data").get("page").get("total").asInt());
    }

    /**
     * 获取收藏夹内视频
     */
    public IteratorCollectionTotal getFavoriteVideos(String mediaId, int page, Map<String, String> cred) {
        JsonNode response = wrap(apiClient.favoriteList().getVideoFavoriteListContent(mediaId, page, toCredential(cred)));
        Assert.notNull(response, "获取收藏夹视频失败");
        return new IteratorCollectionTotal().setData((ArrayNode) response.get("data").get("medias"))
                .setTotalNum(response.get("data").get("has_more").asBoolean() ? 1 : 0);
    }


    /**
     * 获取视频合集的信息
     */
    public JsonNode getSeriesMeta(String seriesId, Map<String, String> cred) {
        return wrap(apiClient.channelSeries().getMeta(1, seriesId, toCredential(cred)));
    }

    /**
     * 获取视频旧合集的信息
     */
    public JsonNode getOldSeriesMeta(String seriesId, Map<String, String> cred) {
        return wrap(apiClient.channelSeries().getMeta(0, seriesId, toCredential(cred)));
    }

    /**
     * 获取up主投稿
     */
    public IteratorCollectionTotal getUpVideos(String upId, int ps, int pn, UserVideoOrderEnum userVideoOrder,
                                               String keyWord, Map<String, String> cred) {
        JsonNode response;
        try {
            response = wrap(apiClient.user().getVideos(upId, ps, pn, userVideoOrder.getValue(),
                    StrUtil.isEmpty(keyWord) ? null : keyWord, toCredential(cred)));
        } catch (Exception e) {
            log.warn("获取UP投稿失败，尝试不带凭据重试: {}", e.getMessage());
            response = wrap(apiClient.user().getVideos(upId, ps, pn, userVideoOrder.getValue(),
                    StrUtil.isEmpty(keyWord) ? null : keyWord, new Credential()));
        }
        Assert.notNull(response, "获取Up视频返回为空");
        Assert.isTrue(response.get("code").asInt() == 0, "获取Up视频失败");
        return new IteratorCollectionTotal()
                .setData((ArrayNode) response.get("data").get("list").get("vlist"))
                .setTotalNum(response.get("data").get("page").get("count").asInt());
    }

    /**
     * 获取up主合集列表
     */
    public JsonNode getUpChannels(String upId, Map<String, String> cred) {
        JsonNode response = wrap(apiClient.user().getChannels(upId, toCredential(cred)));
        Assert.notNull(response, "获取Up合集列表失败");
        Assert.isTrue(response.get("code").asInt() != -1, "获取Up合集失败");
        return response;
    }

    /**
     * 获取个人信息
     */
    public JsonNode getSelfInfo(Map<String, String> cred) {
        JsonNode response = wrap(apiClient.user().getSelfInfo(toCredential(cred)));
        Assert.notNull(response, "获取个人信息失败");
        Assert.isTrue(response.get("code").asInt() != -1, "获取个人信息失败");
        return response;
    }

    /**
     * 获取用户信息
     */
    public JsonNode getUserInfo(String upId, Map<String, String> cred) {
        JsonNode response;
        try {
            response = wrap(apiClient.user().getUserInfo(upId, toCredential(cred)));
        } catch (Exception e) {
            response = null;
        }
        if (response == null || response.get("code").asInt() == -1) {
            response = wrap(apiClient.user().getUserInfo(upId, new Credential()));
        }
        Assert.notNull(response, "获取Up信息失败");
        Assert.isTrue(response.get("code").asInt() != -1, "获取Up信息失败");
        return response;
    }

    /**
     * 生成b站登录二维码
     */
    public JsonNode updateQrcodeData() {
        return wrap(apiClient.login().generateQrcode());
    }

    /**
     * b站二维码登录
     */
    public JsonNode loginWithKey(String key, SysUser user) {
        LoginApi loginApi = apiClient.login();
        BilibiliHttpResponse pollResponse = loginApi.checkStateRaw(key);
        if (pollResponse.status != 200) {
            throw new BilibiliApiException(pollResponse.status, pollResponse.body);
        }
        JsonNode json = apiClient.getApi().parseJson(pollResponse.body);
        if (json == null) {
            throw new BilibiliApiException(-1, "扫码状态查询失败: 无法解析响应");
        }
        int topCode = json.path("code").asInt(-1);
        if (topCode != 0) {
            throw new BilibiliApiException(topCode, json.path("message").asText("扫码状态查询失败"));
        }
        JsonNode data = json.path("data");
        ObjectNode response = wrap(data);
        if (data.path("code").asInt(-1) != 0) {
            return response;
        }

        // 登录成功：优先从轮询响应的 Set-Cookie 里取 Cookie
        Map<String, String> cookies = new LinkedHashMap<>(pollResponse.setCookies());
        String url = data.path("url").asText("");
        // 兼容旧流程：Cookie 直接拼在 data.url 的查询参数里
        extractCookiesFromUrl(url, cookies);
        // 新流程：data.url 是带 ticket 的 crossDomain 链接，需请求后从响应头 Set-Cookie 取 Cookie
        if (isBiliCookieMissing(cookies)) {
            followCrossDomainForCookies(loginApi, url, cookies);
        }

        String sessdata = cookies.get("SESSDATA");
        String biliJct = cookies.get("bili_jct");
        String dedeuserid = cookies.get("DedeUserID");
        if (StrUtil.isBlank(sessdata) || StrUtil.isBlank(biliJct)) {
            log.warn("B站扫码登录成功但未获取到 Cookie，url={}, keys={}", url, cookies.keySet());
            throw new BilibiliApiException(-1, "登录成功但未能获取到 SESSDATA / bili_jct，请重新扫码");
        }

        String refreshToken = data.path("refresh_token").asText("");
        if (StrUtil.isBlank(refreshToken)) {
            refreshToken = firstNotBlank(cookies.get("refresh_token"), cookies.get("ac_time_value"));
        }

        ObjectNode cookieNode = apiClient.getApi().getObjectMapper().createObjectNode();
        cookieNode.put("sessdata", sessdata);
        cookieNode.put("bili_jct", biliJct);
        if (StrUtil.isNotBlank(dedeuserid)) {
            cookieNode.put("dedeuserid", dedeuserid);
        }
        if (StrUtil.isNotBlank(refreshToken)) {
            cookieNode.put("ac_time_value", refreshToken);
        }
        user.setBiliCookies(cookieNode.toString());
        userService.updateById(user);
        return response;
    }

    private void extractCookiesFromUrl(String url, Map<String, String> cookies) {
        if (StrUtil.isBlank(url)) {
            return;
        }
        int queryStart = url.indexOf('?');
        if (queryStart < 0 || queryStart == url.length() - 1) {
            return;
        }
        for (String pair : url.substring(queryStart + 1).split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String name = pair.substring(0, eq);
            String value = pair.substring(eq + 1);
            if (value.isEmpty()) {
                continue;
            }
            if ("SESSDATA".equals(name)) {
                cookies.putIfAbsent(name, value.replace(",", "%2C").replace("/", "%2F"));
            } else if ("bili_jct".equals(name) || "DedeUserID".equals(name)) {
                cookies.putIfAbsent(name, value);
            }
        }
    }

    private boolean isBiliCookieMissing(Map<String, String> cookies) {
        return StrUtil.isBlank(cookies.get("SESSDATA")) || StrUtil.isBlank(cookies.get("bili_jct"));
    }

    /**
     * 手动跟随 crossDomain 跳转（不自动重定向），逐跳收集 Set-Cookie，直到拿到 SESSDATA 和 bili_jct。
     */
    private void followCrossDomainForCookies(LoginApi loginApi, String url, Map<String, String> cookies) {
        if (StrUtil.isBlank(url) || !url.startsWith("http")) {
            return;
        }
        String current = url;
        for (int i = 0; i < 3; i++) {
            BilibiliHttpResponse res = loginApi.followCrossDomain(current, cookies);
            cookies.putAll(res.setCookies());
            if (!isBiliCookieMissing(cookies)) {
                return;
            }
            String location = res.headers.get("Location");
            if (res.status < 300 || res.status >= 400 || StrUtil.isBlank(location)) {
                return;
            }
            HttpUrl base = HttpUrl.parse(current);
            HttpUrl next = base != null ? base.resolve(location) : null;
            if (next == null) {
                return;
            }
            current = next.toString();
        }
    }

    private static String firstNotBlank(String... values) {
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value;
            }
        }
        return "";
    }

    /**
     * 获取up主视频列表并解析为SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getUpVideoListFromBilibili(String upId, int ps, int pn,
                                                                                   UserVideoOrderEnum userVideoOrder,
                                                                                   String keyWord,
                                                                                   Map<String, String> cred) {
        IteratorCollectionTotal collectionTotal = getUpVideos(upId, ps, pn, userVideoOrder, keyWord, cred);
        List<SimpleVideoInfo> data = new ArrayList<>();
        collectionTotal.getData().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(CommonUtil.parseStrTime(jsonNode.get("length").asText()))
                    .setBvid(jsonNode.get("bvid").asText())
                    .setCreateTime(jsonNode.get("created").asLong())
                    .setTitle(jsonNode.get("title").asText());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(collectionTotal.getTotalNum());
        return result;
    }

    /**
     * 获取多p视频合集并解析为SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getPartVideosFromBilibili(String bvid,
                                                                                  Map<String, String> cred) {
        SimpleVideoInfo video = getSimpleVideoInfoByBvidOrUrl(bvid);
        BilibiliFullVideo bilibiliFullVideo = getFullVideoBySimpleVideo(video, cred);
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

    /**
     * 根据合集id获取视频列表并封装为SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getCollectionVideoListFromBilibili(String collectionId,
                                                                                           int ps, int pn,
                                                                                           CollectionVideoOrderEnum collectionVideoOrder,
                                                                                           Map<String, String> cred) {
        IteratorCollectionTotal collectionVideos = null;
        try {
            collectionVideos = getCollectionVideos(collectionId, ps, pn, collectionVideoOrder, cred);
        } catch (Throwable e) {
            log.error("获取合集失败: ", e);
            throw new RuntimeException(e);
        }
        List<SimpleVideoInfo> data = new ArrayList<>();
        collectionVideos.getData().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(jsonNode.get("duration").asInt())
                    .setBvid(jsonNode.get("bvid").asText())
                    .setCreateTime(jsonNode.get("pubdate").asLong())
                    .setTitle(jsonNode.get("title").asText());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(collectionVideos.getTotalNum());
        return result;
    }

    /**
     * 根据旧合集id获取视频列表并封装为SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getOldCollectionVideoListFromBilibili(String collectionId,
                                                                                              int ps, int pn,
                                                                                              CollectionVideoOrderEnum collectionVideoOrder,
                                                                                              Map<String, String> cred) {
        IteratorCollectionTotal collectionVideos = null;
        try {
            collectionVideos = getOldCollectionVideos(collectionId, ps, pn, collectionVideoOrder, cred);
        } catch (Throwable e) {
            log.error("获取旧合集失败: ", e);
            throw new RuntimeException(e);
        }
        List<SimpleVideoInfo> data = new ArrayList<>();
        collectionVideos.getData().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(jsonNode.get("duration").asInt())
                    .setBvid(jsonNode.get("bvid").asText())
                    .setCreateTime(jsonNode.get("pubdate").asLong())
                    .setTitle(jsonNode.get("title").asText());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(collectionVideos.getTotalNum());
        return result;
    }

    /**
     * 根据收藏夹id获取视频列表并封装为SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getFavoriteVideoListFromBilibili(String favoriteId, int page,
                                                                                         Map<String, String> cred) {
        IteratorCollectionTotal favoriteVideos = getFavoriteVideos(favoriteId, page, cred);
        List<SimpleVideoInfo> data = new ArrayList<>();
        favoriteVideos.getData().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(jsonNode.get("duration").asInt())
                    .setBvid(jsonNode.get("bvid").asText())
                    .setCreateTime(jsonNode.get("fav_time").asLong())
                    .setTitle(jsonNode.get("title").asText());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(favoriteVideos.getTotalNum());
        return result;
    }

    /**
     * 获取b站所有表情列表
     */
    public JsonNode getAllEmoji(Map<String, String> cred) {
        JsonNode data = apiClient.emoji().getAllEmoji(toCredential(cred));
        Assert.notNull(data, "获取emoji信息失败");
        return data;
    }

    /**
     * 获取b站所有表情内容
     */
    public JsonNode getEmojiDetail(Map<String, String> cred, String emojiId) {
        JsonNode data = apiClient.emoji().getEmojiDetail(emojiId);
        Assert.notNull(data, "获取emojiDetail信息失败");
        return data;
    }
}
