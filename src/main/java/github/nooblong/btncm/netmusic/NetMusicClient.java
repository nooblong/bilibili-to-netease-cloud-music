package github.nooblong.btncm.netmusic;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.BaseModule;
import github.nooblong.btncm.netmusicapi.NetMusicApiClient;
import github.nooblong.btncm.netmusicapi.NetMusicContext;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.CommonUtil;
import github.nooblong.btncm.utils.OkUtil;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 网易云业务逻辑层：负责用户 Cookie 的读取/落库以及业务调用编排，
 * 具体接口定义与请求构造在 netmusicapi 包中。
 */
@Slf4j
@Component
public class NetMusicClient {

    private final OkHttpClient templateClient;
    private final NetMusicApiClient apiClient;
    private final IUserService userService;

    public NetMusicClient(NetMusicApiClient apiClient, IUserService userService) {
        this.apiClient = apiClient;
        this.userService = userService;
        this.templateClient = new OkHttpClient.Builder()
                .readTimeout(1, TimeUnit.MINUTES)
                .writeTimeout(1, TimeUnit.MINUTES)
                .connectTimeout(1, TimeUnit.MINUTES)
                .build();
    }

    /**
     * 创建一次接口调用的上下文，并收集本次响应中的 Set-Cookie
     */
    private NetMusicContext createContext(Long userId) {
        List<Cookie> cookiesByUser = userService.getNeteaseOkhttpCookie(userId);
        Map<String, String> rawCookieMap = new LinkedHashMap<>();
        for (Cookie cookie : cookiesByUser) {
            rawCookieMap.put(cookie.name(), cookie.value());
        }
        final List<Cookie> responseCookies = new ArrayList<>();
        OkHttpClient client = templateClient.newBuilder()
                .cookieJar(new CookieJar() {
                    @Override
                    public void saveFromResponse(@Nullable HttpUrl url, @Nullable List<Cookie> cookies) {
                        if (cookies != null && !cookies.isEmpty()) {
                            responseCookies.addAll(cookies);
                        }
                    }

                    @Override
                    @Nonnull
                    public List<Cookie> loadForRequest(@Nullable HttpUrl url) {
                        // 标准接口的 Cookie 头由 NeteaseRequest 按 netease-js-api 规则手动拼装
                        return Collections.emptyList();
                    }
                })
                .protocols(Collections.singletonList(Protocol.HTTP_1_1))
                .build();
        return new NetMusicContext(rawCookieMap, client, responseCookies);
    }

    private JsonNode execute(Long userId, BaseModule module, Map<String, Object> queryMap) {
        return apiClient.execute(module, queryMap, createContext(userId));
    }

    /**
     * 登录状态
     */
    public JsonNode loginStatus(Long userId) {
        return execute(userId, apiClient.loginStatus(), Collections.emptyMap());
    }

    /**
     * 检查是否登录
     */
    public boolean checkLogin(Long userId) {
        JsonNode loginstatus = loginStatus(userId);
        return loginstatus.has("account") &&
                loginstatus.get("account").get("id") != null &&
                loginstatus.get("profile") != null &&
                loginstatus.get("profile").get("userId") != null;
    }

    /**
     * 获取登录二维码 unikey
     */
    public JsonNode loginQrKey(Long userId) {
        return execute(userId, apiClient.loginQrKey(), Collections.emptyMap());
    }

    /**
     * 轮询扫码状态；参考 login_qr_check.js，仅 code=803 时将 Set-Cookie 落库
     */
    public JsonNode loginQrCheck(String key, Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("key", key);
        NetMusicContext context = createContext(userId);
        JsonNode result = apiClient.execute(apiClient.loginQrCheck(), params, context);
        if (result != null && result.path("code").asInt(-1) == 803) {
            saveQrLoginCookies(userId, context.getResponseCookies());
        }
        return result;
    }

    /**
     * 刷新登录 Cookie
     */
    public JsonNode loginRefresh(Long userId) {
        NetMusicContext context = createContext(userId);
        JsonNode result = apiClient.execute(apiClient.loginRefresh(), Collections.emptyMap(), context);
        refreshCookies(userId, context.getResponseCookies());
        return result;
    }

    /**
     * 匿名注册并更新游客 token
     */
    public JsonNode registerAnonymous(Long userId) {
        NetMusicContext context = createContext(userId);
        JsonNode result = apiClient.execute(apiClient.registerAnonymous(), Collections.emptyMap(), context);
        for (Cookie cookie : context.getResponseCookies()) {
            if ("MUSIC_A".equals(cookie.name()) && StrUtil.isNotBlank(cookie.value())) {
                log.info("设置游客token成功!");
                OkUtil.anonymousToken = cookie.value();
            }
        }
        return result;
    }

    /**
     * 参考 login_qr_check.js：扫码登录成功（code=803）时把本次响应的 Set-Cookie 写入用户 Cookie
     */
    private void saveQrLoginCookies(Long userId, List<Cookie> responseCookies) {
        if (responseCookies == null || responseCookies.isEmpty()) {
            log.warn("扫码登录成功但未获取到Set-Cookie, 用户id: {}", userId);
            return;
        }
        userService.updateNeteaseCookieByOkhttpCookie(userId, responseCookies);
        log.info("扫码登录成功，已更新网易cookie, 用户id: {}, cookie数量: {}", userId, responseCookies.size());
    }

    /**
     * 刷新接口返回的 Set-Cookie 只更新本地已有 Cookie 字段
     */
    private void refreshCookies(Long userId, List<Cookie> responseCookies) {
        if (responseCookies == null || responseCookies.isEmpty()) {
            return;
        }
        log.info("遇到网易用户set-cookie请求, 用户id: {}", userId);
        try {
            ObjectNode objectNode = CommonUtil.cookieListToObjectNode(responseCookies);
            Map<String, String> neteaseCookieMap = userService.getNeteaseCookieMap(userId);
            objectNode.fields().forEachRemaining(entry -> {
                if (neteaseCookieMap.containsKey(entry.getKey()) && StrUtil.isNotBlank(entry.getValue().asText())) {
                    neteaseCookieMap.put(entry.getKey(), entry.getValue().asText());
                }
            });
            userService.updateNeteaseCookieByCookieMap(userId, neteaseCookieMap);
            log.info("刷新网易cookie成功, 用户id: {}", userId);
        } catch (Exception e) {
            log.error("刷新网易cookie出错: ", e);
        }
    }

    // -------------------------------业务接口--------------------------------------

    /**
     * 获取用户播客列表
     */
    public JsonNode getUserVoiceList(Long userId) {
        return getVoiceListSearch(Collections.emptyMap(), userId).get("data");
    }

    public JsonNode getVoiceListSearch(Map<String, Object> queryMap, Long userId) {
        return execute(userId, apiClient.voiceListSearch(), queryMap);
    }

    /**
     * 获取用户播客详情
     */
    public JsonNode getVoiceListDetail(String voiceListId, Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("voiceListId", voiceListId);
        return getMusicData(params, userId, apiClient.voiceListDetail()).get("data");
    }

    /**
     * 根据播客列表id获取声音列表
     */
    public JsonNode getVoiceList(String voiceListId, Long userId, Long offset) {
        Map<String, Object> params = new HashMap<>();
        params.put("offset", offset);
        params.put("voiceListId", voiceListId);
        return getMusicData(params, userId, apiClient.voiceList()).get("data");
    }

    /**
     * 根据播客列表id获取用户播客详情
     */
    public JsonNode getVoiceListDetailByUserId(String voiceListId, Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("voiceListId", voiceListId);
        return getMusicData(params, userId, apiClient.voiceListDetail()).get("data");
    }

    /**
     * 获取声音详情
     */
    public JsonNode voiceDetail(String voiceId, Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("id", voiceId);
        return getMusicData(params, userId, apiClient.voiceDetail());
    }

    private JsonNode getMusicData(Map<String, Object> params, Long userId, BaseModule module) {
        return execute(userId, module, params);
    }

    /**
     * 上传音频到网易云，返回声音 id
     */
    public String uploadAudio(String ext, String uploadName, Path path, String voiceListId,
                              String coverImgId, String categoryId, String secondCategoryId,
                              String description, String privacy, Long userId, Long uploadDetailId) {
        NetMusicContext context = createContext(userId);
        return apiClient.audioUpload().upload(context, ext, uploadName, path, voiceListId,
                coverImgId, categoryId, secondCategoryId, description, privacy, uploadDetailId);
    }

    /**
     * 上传封面并裁剪，返回图片 id
     */
    public String uploadImage(String imagePath, String imgX, String imgY, String size, Long userId) {
        NetMusicContext context = createContext(userId);
        return apiClient.imageUpload().upload(context, imagePath, imgX, imgY, size);
    }
}
