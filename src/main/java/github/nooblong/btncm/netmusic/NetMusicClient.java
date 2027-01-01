package github.nooblong.btncm.netmusic;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.NetMusicApi;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.CommonUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Cookie;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 网易云业务逻辑层：负责用户 Cookie 的读取/落库以及业务调用编排，
 * 具体接口定义与请求构造在 netmusicapi 包中。
 */
@Slf4j
@Component
public class NetMusicClient {

    private final NetMusicApi netMusicApi;
    private final IUserService userService;

    public NetMusicClient(IUserService userService) {
        this.userService = userService;
        this.netMusicApi = new NetMusicApi();
    }

    private Map<String, String> getCookies(Long userId) {
        List<Cookie> cookiesByUser = userService.getNeteaseOkhttpCookie(userId);
        Map<String, String> cookieMap = new LinkedHashMap<>();
        for (Cookie cookie : cookiesByUser) {
            cookieMap.put(cookie.name(), cookie.value());
        }
        return cookieMap;
    }

    /**
     * 登录状态
     */
    public JsonNode loginStatus(Long userId) {
        return netMusicApi.loginStatus(getCookies(userId));
    }

    /**
     * 获取登录二维码 unikey
     */
    public JsonNode loginQrKey(Long userId) {
        return netMusicApi.loginQrKey(getCookies(userId));
    }

    /**
     * 轮询扫码状态；仅 code=803 时把响应 Set-Cookie 落库
     */
    public JsonNode loginQrCheck(String key, Long userId) {
        return netMusicApi.loginQrCheck(key, getCookies(userId),
                responseCookies -> saveQrLoginCookies(userId, responseCookies));
    }

    /**
     * 刷新登录 Cookie
     */
    public JsonNode loginRefresh(Long userId) {
        return netMusicApi.loginRefresh(getCookies(userId),
                responseCookies -> refreshCookies(userId, responseCookies));
    }

    /**
     * 匿名注册并更新游客 token
     */
    public JsonNode registerAnonymous(Long userId) {
        return netMusicApi.registerAnonymous(getCookies(userId), responseCookies -> {
            for (Cookie cookie : responseCookies) {
                if ("MUSIC_A".equals(cookie.name()) && StrUtil.isNotBlank(cookie.value())) {
                    log.info("设置游客token成功!");
                }
            }
        });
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
            Long newExpireAt = CommonUtil.extractCookieExpireAt(responseCookies);
            Long expireAt = newExpireAt != null ? newExpireAt : userService.getNeteaseCookieExpireAt(userId);
            userService.updateNeteaseCookieByCookieMap(userId, neteaseCookieMap, expireAt);
            log.info("刷新网易cookie成功, 用户id: {}, 过期时间: {}", userId, expireAt);
        } catch (Exception e) {
            log.error("刷新网易cookie出错: ", e);
        }
    }

    // -------------------------------业务接口--------------------------------------

    /**
     * 获取用户播客列表
     */
    public JsonNode getUserVoiceList(Long userId) {
        return netMusicApi.voiceListSearch(getCookies(userId)).get("data");
    }

    /**
     * 搜索用户播客
     */
    public JsonNode getVoiceListSearch(String podcastName, int limit, int offset, Long userId) {
        return netMusicApi.voiceListSearch(podcastName, limit, offset, getCookies(userId));
    }

    /**
     * 根据播客列表id获取用户播客详情
     */
    public JsonNode getVoiceListDetailByUserId(String voiceListId, Long userId) {
        return netMusicApi.voiceListDetail(voiceListId, getCookies(userId)).get("data");
    }

    /**
     * 获取声音详情
     */
    public JsonNode voiceDetail(String voiceId, Long userId) {
        return netMusicApi.voiceDetail(voiceId, getCookies(userId));
    }

    /**
     * 上传音频到网易云，返回声音 id
     */
    public String uploadAudio(String ext, String uploadName, Path path, String voiceListId,
                              String coverImgId, String categoryId, String secondCategoryId,
                              String description, String privacy, Long userId) {
        return netMusicApi.uploadAudio(ext, uploadName, path, voiceListId, coverImgId,
                categoryId, secondCategoryId, description, privacy, getCookies(userId));
    }

    /**
     * 上传封面并裁剪，返回图片 id
     */
    public String uploadImage(String imagePath, String imgX, String imgY, String size, Long userId) {
        return netMusicApi.uploadImage(imagePath, imgX, imgY, size, getCookies(userId));
    }
}
