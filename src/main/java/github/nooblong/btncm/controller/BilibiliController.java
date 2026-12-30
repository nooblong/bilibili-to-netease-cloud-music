package github.nooblong.btncm.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.fasterxml.jackson.databind.JsonNode;
import github.nooblong.btncm.bilibili.BilibiliAuthService;
import github.nooblong.btncm.bilibili.BilibiliCredentialManager;
import github.nooblong.btncm.bilibili.BilibiliFullVideo;
import github.nooblong.btncm.bilibili.BilibiliUserService;
import github.nooblong.btncm.bilibili.BilibiliVideoService;
import github.nooblong.btncm.bilibili.SimpleVideoInfo;
import github.nooblong.btncm.bilibili.VideoInfoResponse;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.entity.ExpiringCache;
import github.nooblong.btncm.entity.QrResponse;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.entity.UploadDetail;
import github.nooblong.btncm.utils.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.awt.image.BufferedImage;
import java.util.Map;

/**
 * b站接口
 */
@RestController
@RequestMapping("/bilibili")
@Slf4j
public class BilibiliController {

    final BilibiliVideoService videoService;
    final BilibiliUserService userService;
    final BilibiliAuthService authService;
    final BilibiliCredentialManager credentialManager;

    public BilibiliController(BilibiliVideoService videoService,
                              BilibiliUserService userService,
                              BilibiliAuthService authService,
                              BilibiliCredentialManager credentialManager) {
        this.videoService = videoService;
        this.userService = userService;
        this.authService = authService;
        this.credentialManager = credentialManager;
    }

    /**
     * 获取up主的合集列表
     */
    @GetMapping("/getUpChannels")
    public Result<JsonNode> getUpChannels(@RequestParam(name = "upId") String upId) {
        JsonNode upChannels = userService.getUpChannels(upId);
        return Result.ok("ok", upChannels);
    }

    /**
     * 获取当前账号的b站信息
     */
    @GetMapping("/getSelfInfo")
    public Result<JsonNode> getSelfInfo() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        JsonNode upChannels = authService.getSelfInfo(credentialManager.ofUser(sysUser));
        return Result.ok("ok", upChannels);
    }

    /**
     * 获取当前账号的 B 站 Cookie 过期时间与大会员状态
     */
    @GetMapping("/getCookieInfo")
    public Result<Map<String, Object>> getCookieInfo() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        return Result.ok("ok", authService.getCookieInfo(credentialManager.ofUser(sysUser)));
    }

    /**
     * 获取当前系统共用的 B 站账号信息（BilibiliCredentialManager 缓存中的凭据）
     */
    @GetMapping("/getCurrentCookieInfo")
    public Result<Map<String, Object>> getCurrentCookieInfo() {
        return Result.ok("ok", authService.getCookieInfo(credentialManager.currentOrAnonymous()));
    }

    /**
     * 主动刷新当前账号的 B 站 Cookie
     */
    @PostMapping("/refreshCookie")
    public Result<Map<String, Object>> refreshCookie() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        Credential credential = credentialManager.ofUser(sysUser);
        if (!credential.hasSessdata()) {
            return Result.fail("尚未绑定 B 站 Cookie");
        }
        if (!credential.hasAcTimeValue()) {
            return Result.fail("缺少 ac_time_value，无法刷新 Cookie，请重新扫码登录");
        }
        try {
            Credential refreshed = authService.refresh(credential);
            credentialManager.save(sysUser.getId(), refreshed);
            return Result.ok("Cookie 刷新成功", authService.getCookieInfo(refreshed));
        } catch (Exception e) {
            log.warn("刷新B站Cookie失败, 用户id: {}, 原因: {}", sysUser.getId(), e.getMessage());
            return Result.fail("刷新 Cookie 失败，Cookie 可能已失效，请重新扫码登录");
        }
    }

    /**
     * 根据bvid获取视频信息
     */
    @GetMapping("/getVideoInfo")
    public Result<VideoInfoResponse> getVideoInfo(@RequestParam(name = "bvid") String bvid,
                                                  @RequestParam(required = false, name = "cid") String cid) {
        SimpleVideoInfo simpleVideoInfo = videoService.getSimpleVideoInfoByBvidOrUrl(bvid);
        simpleVideoInfo.setCid(cid);
        BilibiliFullVideo bilibiliFullVideo = videoService.getFullVideoBySimpleVideo(simpleVideoInfo);
        VideoInfoResponse videoInfoResponse = new VideoInfoResponse()
                .setImage(bilibiliFullVideo.getVideoInfo().get("data").get("pic").asText())
                .setTitle(bilibiliFullVideo.getTitle())
                .setPages(bilibiliFullVideo.getVideoInfo().get("data").get("pages"))
                .setAuthor(bilibiliFullVideo.getAuthor())
                .setUid(bilibiliFullVideo.getUserId());
        return Result.ok("查询成功", videoInfoResponse);
    }

    /**
     * 根据uid获取用户信息
     */
    @GetMapping("/getUserInfo")
    public Result<JsonNode> getUserInfo(@RequestParam(name = "uid") String uid) {
        JsonNode jsonResponse = userService.getUserInfo(uid);
        return Result.ok("查询成功", jsonResponse);
    }

    /**
     * 根据收藏夹id获取视频列表
     */
    @GetMapping("/getFavoriteList")
    public Result<JsonNode> getUserFavoriteList(@RequestParam(name = "uid") String uid) {
        JsonNode favoriteList = userService.getUserFavoriteList(uid);
        return Result.ok("查询成功", favoriteList);
    }

    /**
     * 设置当前用户的b站cookie
     */
    @PostMapping("/setBiliCookies")
    public Result<JsonNode> setBiliCookies(@RequestBody JsonNode jsonNode) {
        SysUser user = JwtUtil.verifierFromContext();
        Credential credential = credentialManager.parse(jsonNode.toString());
        credentialManager.save(user, credential);
        JsonNode upChannels = authService.getSelfInfo(credential);
        return Result.ok("ok", upChannels);
    }

    /**
     * 获取登录二维码
     */
    @GetMapping("/getQrBili")
    public Result<QrResponse> getQrUrl() {
        JwtUtil.verifierFromContext();
        JsonNode data = authService.updateQrcodeData();
        String unikey = data.get("data").get("qrcode_key").asText();
        BufferedImage generate = QrCodeUtil.generate(data.get("data").get("url").asText(), 300, 300);
        QrResponse qrResponse = new QrResponse();
        qrResponse.setImage(NetMusicController.bufferedImageToBase64(generate));
        qrResponse.setUniqueKey(unikey);
        return Result.ok("ok", qrResponse);
    }

    /**
     * 二维码登录
     */
    @GetMapping("/checkQrBili")
    public Result<JsonNode> getQrUrl(@RequestParam("key") String key) {
        SysUser user = JwtUtil.verifierFromContext();
        return Result.ok("ok", authService.loginWithKey(key, user));
    }

    public ExpiringCache<JsonNode> emojiList = new ExpiringCache<>(72 * 60 * 60 * 1000L, this::getAllEmoji);

    /**
     * 获取emoji列表
     */
    @GetMapping("/allEmoji")
    public Result<JsonNode> allEmoji() {
        return Result.ok("ok", emojiList.get());
    }

    public JsonNode getAllEmoji() {
        return userService.getAllEmoji();
    }

    /**
     * 获取emoji图片
     */
    @GetMapping("/emojiDetail")
    public Result<JsonNode> emojiDetail(@RequestParam("id") String id) {
        JsonNode emojiDetail = userService.getEmojiDetail(id);
        return Result.ok("ok", emojiDetail);
    }

    /**
     * 下载审核未通过
     */
    @GetMapping("/download")
    public Result<String> download(@RequestParam("bvid") String bvid,
                                   @RequestParam("cid") String cid,
                                   @RequestParam(value = "id", required = false) String id) {
        String url = videoService.getAudioUrlSimple(bvid, cid);
        if (StrUtil.isNotBlank(id)) {
            UploadDetail byId = Db.getById(Long.parseLong(id), UploadDetail.class);
            byId.setInstanceId(byId.getInstanceId() + 1);
            Db.updateById(byId);
        }
        return Result.ok("ok", url);
    }

    /**
     * 下载b站视频
     */
    @GetMapping("/downloadAll")
    public Result<String> downloadAll(@RequestParam("bvid") String bvid,
                                      @RequestParam("cid") String cid,
                                      @RequestParam(value = "id", required = false) String id,
                                      @RequestParam(value = "type", defaultValue = "m4a") String type) {
        SimpleVideoInfo simpleVideoInfo = videoService.getSimpleVideoInfoByBvidOrUrl(bvid);
        bvid = simpleVideoInfo.getBvid();
        String url = videoService.getAudioUrlSimple(bvid, cid);
        if (StrUtil.isNotBlank(id)) {
            UploadDetail byId = Db.getById(Long.parseLong(id), UploadDetail.class);
            byId.setInstanceId(byId.getInstanceId() + 1);
            Db.updateById(byId);
        }
        return switch (type) {
            case "m4a" -> {
                Map<String, String> m4aBest = videoService.getM4aBest(bvid, cid);
                yield Result.ok(m4aBest.get("quality"), m4aBest.get("url"));
            }
            case "mp4" -> {
                Map<String, String> mp4Best = videoService.getMp4Best(bvid, cid, false);
                yield Result.ok(mp4Best.get("quality"), mp4Best.get("url"));
            }
            case "flv" -> {
                Map<String, String> flvBest = videoService.getFlvBest(bvid, cid);
                yield Result.ok(flvBest.get("quality"), flvBest.get("url"));
            }
            case "h5" -> {
                Map<String, String> mp4Best = videoService.getMp4Best(bvid, cid, true);
                yield Result.ok(mp4Best.get("quality"), mp4Best.get("url"));
            }
            default -> Result.ok("ok", url);
        };
    }

}
