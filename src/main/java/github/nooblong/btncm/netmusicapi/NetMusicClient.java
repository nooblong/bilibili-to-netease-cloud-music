package github.nooblong.btncm.netmusicapi;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 处理网易云接口相关
 */
@Slf4j
@Component
public class NetMusicClient {

    private final OkHttpClient templateClient;
    private final ApplicationContext applicationContext;
    private final IUserService userService;

    public NetMusicClient(ApplicationContext applicationContext, IUserService userService) {
        this.userService = userService;
        this.templateClient = new OkHttpClient.Builder()
                .readTimeout(1, TimeUnit.MINUTES)
                .writeTimeout(1, TimeUnit.MINUTES)
                .connectTimeout(1, TimeUnit.MINUTES)
                .build();
        this.applicationContext = applicationContext;
    }

    /**
     * 每个用户需要创建一个Okhttp客户端来发送请求
     */
    public OkHttpClient generateClient(Long userId, List<Cookie> cookiesByUser, String beanKey, boolean sendJarCookies,
                                       List<Cookie> responseCookies) {
        return templateClient.newBuilder()
                .cookieJar(new CookieJar() {
                    @Override
                    public void saveFromResponse(@Nullable HttpUrl url, @Nullable List<Cookie> cookies) {
                        if (responseCookies != null && cookies != null) {
                            responseCookies.addAll(cookies);
                        }
                        handleSavedCookies(userId, cookies, beanKey);
                    }

                    @Override
                    @Nonnull
                    public List<Cookie> loadForRequest(@Nullable HttpUrl url) {
                        // 标准接口的 Cookie 头已按 netease-js-api 规则自行拼装，
                        // 这里返回空列表，避免 OkHttp 用 CookieJar 覆盖手动设置的 Cookie 头
                        return sendJarCookies ? cookiesByUser : Collections.emptyList();
                    }
                })
                .protocols(Collections.singletonList(Protocol.HTTP_1_1))
                .build();
    }

    /**
     * 与 netease-js-api 一致：登录接口、刷新接口、匿名注册接口的 Set-Cookie 需要落库/更新
     */
    private void handleSavedCookies(Long userId, List<Cookie> cookies, String beanKey) {
        if (cookies == null || cookies.isEmpty()) {
            return;
        }
        if ("loginQrCheck".equals(beanKey)) {
            // 扫码状态轮询只有 code=803 才落库，在拿到响应体后统一处理，避免 801/802 的零散 Set-Cookie 覆盖现有 Cookie
            return;
        }
        if ("login".equals(beanKey) || "loginCellphone".equals(beanKey)) {
            if (cookies.size() > 5) {
                userService.updateNeteaseCookieByOkhttpCookie(userId, cookies);
            }
            return;
        }
        if ("loginRefresh".equals(beanKey)) {
            log.info("遇到网易用户set-cookie请求, 用户id: {}", userId);
            try {
                ObjectNode objectNode = CommonUtil.cookieListToObjectNode(cookies);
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
            return;
        }
        if ("registerAnonymous".equals(beanKey)) {
            for (Cookie cookie : cookies) {
                if ("MUSIC_A".equals(cookie.name()) && StrUtil.isNotBlank(cookie.value())) {
                    log.info("设置游客token成功!");
                    OkUtil.anonymousToken = cookie.value();
                }
            }
        }
    }

    /**
     * 根据用户id+接口名字（bean的名字）来调用网易云接口
     */
    public JsonNode getMusicDataByUserId(Map<String, Object> queryMap, String key, Long userId) {
        List<Cookie> cookiesByUser = userService.getNeteaseOkhttpCookie(userId);
        Map<String, String> rawCookieMap = new LinkedHashMap<>();
        for (Cookie cookie : cookiesByUser) {
            rawCookieMap.put(cookie.name(), cookie.value());
        }
        BaseModule baseModule = applicationContext.getBean(key, BaseModule.class);
        ObjectMapper objectMapper = new ObjectMapper();
        ObjectNode paramNode = objectMapper.createObjectNode();
        baseModule.genParams(paramNode, queryMap);
        Map<String, String> headerMap = new LinkedHashMap<>();
        baseModule.genHeader(headerMap);
        List<Cookie> responseCookies = new ArrayList<>();
        OkHttpClient client = generateClient(userId, cookiesByUser, key, baseModule.customExecute(), responseCookies);

        JsonNode result;
        if (baseModule.customExecute()) {
            result = baseModule.execute(paramNode, headerMap, client);
        } else {
            result = NeteaseRequest.execute(baseModule, paramNode, headerMap, queryMap, rawCookieMap, client);
        }
        baseModule.postProcess(result);
        if ("loginQrCheck".equals(key) && result != null && result.path("code").asInt(-1) == 803) {
            saveQrLoginCookies(userId, responseCookies);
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
     * 检查是否登录
     */
    public boolean checkLogin(Long userId) {
        JsonNode loginstatus = getMusicDataByUserId(new HashMap<>(), "loginStatus", userId);
        return loginstatus.has("account") &&
                loginstatus.get("account").get("id") != null &&
                loginstatus.get("profile") != null &&
                loginstatus.get("profile").get("userId") != null;
    }

    // -------------------------------Common Api--------------------------------------

    /**
     * 获取用户播客列表
     */
    public JsonNode getUserVoiceList(Long userId) {
        Map<String, Object> queryMap = new HashMap<>();
        return this.getMusicDataByUserId(queryMap, "voiceListSearch", userId).get("data");
    }

    /**
     * 获取用户播客详情
     */
    public JsonNode getVoiceListDetail(String voiceListId, Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("voiceListId", voiceListId);
        // 获取歌单信息
        return this.getMusicDataByUserId(params, "voiceListDetail", userId).get("data");
    }

    /**
     * 根据播客列表id获取声音列表
     */
    public JsonNode getVoiceList(String voiceListId, Long userId, Long offset) {
        Map<String, Object> params = new HashMap<>();
        params.put("offset", offset);
        params.put("voiceListId", voiceListId);
        // 获取歌单信息
        return this.getMusicDataByUserId(params, "voiceList", userId).get("data");
    }

    /**
     * 根据播客列表id获取用户播客详情
     */
    public JsonNode getVoiceListDetailByUserId(String voiceListId, Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("voiceListId", voiceListId);
        // 获取歌单信息
        return this.getMusicDataByUserId(params, "voiceListDetail", userId).get("data");
    }

}
