package github.nooblong.btncm.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.fasterxml.jackson.databind.JsonNode;
import github.nooblong.btncm.bilibili.BilibiliClient;
import github.nooblong.btncm.bilibili.BilibiliCredentialManager;
import github.nooblong.btncm.bilibili.BilibiliFullVideo;
import github.nooblong.btncm.bilibili.SimpleVideoInfo;
import github.nooblong.btncm.bilibili.VideoInfoResponse;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.entity.ExpiringCache;
import github.nooblong.btncm.entity.QrResponse;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.entity.UploadDetail;
import github.nooblong.btncm.utils.JwtUtil;
import org.springframework.web.bind.annotation.*;

import java.awt.image.BufferedImage;
import java.util.Map;

/**
 * b站接口
 */
@RestController
@RequestMapping("/bilibili")
public class BilibiliController {

    final BilibiliClient bilibiliClient;
    final BilibiliCredentialManager credentialManager;

    public BilibiliController(BilibiliClient bilibiliClient,
                              BilibiliCredentialManager credentialManager) {
        this.bilibiliClient = bilibiliClient;
        this.credentialManager = credentialManager;
    }

    /**
     * 获取up主的合集列表
     */
    @GetMapping("/getUpChannels")
    public Result<JsonNode> getUpChannels(@RequestParam(name = "upId") String upId) {
        JsonNode upChannels = bilibiliClient.getUpChannels(upId);
        return Result.ok("ok", upChannels);
    }

    /**
     * 获取当前账号的b站信息
     */
    @GetMapping("/getSelfInfo")
    public Result<JsonNode> getSelfInfo() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        JsonNode upChannels = bilibiliClient.getSelfInfo(credentialManager.ofUser(sysUser));
        return Result.ok("ok", upChannels);
    }

    /**
     * 根据bvid获取视频信息
     */
    @GetMapping("/getVideoInfo")
    public Result<VideoInfoResponse> getVideoInfo(@RequestParam(name = "bvid") String bvid,
                                                  @RequestParam(required = false, name = "cid") String cid) {
        SimpleVideoInfo simpleVideoInfo = bilibiliClient.getSimpleVideoInfoByBvidOrUrl(bvid);
        simpleVideoInfo.setCid(cid);
        BilibiliFullVideo bilibiliFullVideo = bilibiliClient.getFullVideoBySimpleVideo(simpleVideoInfo);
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
        JsonNode jsonResponse = bilibiliClient.getUserInfo(uid);
        return Result.ok("查询成功", jsonResponse);
    }

    /**
     * 根据合集id获取视频列表
     */
    @GetMapping("/getSeriesInfo")
    public Result<JsonNode> getSeriesInfo(@RequestParam(name = "id") String id) {
        JsonNode seriesMeta1 = bilibiliClient.getSeriesMeta(id);
        return Result.ok("查询成功", seriesMeta1);
    }

    /**
     * 根据旧合集id获取视频列表
     */
    @GetMapping("/getOldSeriesInfo")
    public Result<JsonNode> getOldSeriesInfo(@RequestParam(name = "id") String id) {
        JsonNode seriesMeta1 = bilibiliClient.getOldSeriesMeta(id);
        return Result.ok("查询成功", seriesMeta1);
    }

    /**
     * 根据收藏夹id获取视频列表
     */
    @GetMapping("/getFavoriteList")
    public Result<JsonNode> getUserFavoriteList(@RequestParam(name = "uid") String uid) {
        JsonNode favoriteList = bilibiliClient.getUserFavoriteList(uid);
        return Result.ok("查询成功", favoriteList);
    }

    /**
     * 根据视频id获取视频属于的合集
     */
    @GetMapping("/getSeriesIdByBvid")
    public Result<String> getSeriesIdByBvid(@RequestParam(name = "url") String url) {
        SimpleVideoInfo video = bilibiliClient.getSimpleVideoInfoByBvidOrUrl(url);
        BilibiliFullVideo bilibiliFullVideo = bilibiliClient.getFullVideoBySimpleVideo(video);
        if (!bilibiliFullVideo.getHasSeries()) {
            return Result.fail("视频没有合集");
        }
        return Result.ok("ok", bilibiliFullVideo.getMySeriesId());
    }

    /**
     * 设置当前用户的b站cookie
     */
    @PostMapping("/setBiliCookies")
    public Result<JsonNode> setBiliCookies(@RequestBody JsonNode jsonNode) {
        SysUser user = JwtUtil.verifierFromContext();
        Credential credential = credentialManager.parse(jsonNode.toString());
        credentialManager.save(user, credential);
        JsonNode upChannels = bilibiliClient.getSelfInfo(credential);
        return Result.ok("ok", upChannels);
    }

    /**
     * 获取登录二维码
     */
    @GetMapping("/getQrBili")
    public Result<QrResponse> getQrUrl() {
        JwtUtil.verifierFromContext();
        JsonNode data = bilibiliClient.updateQrcodeData();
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
        return Result.ok("ok", bilibiliClient.loginWithKey(key, user));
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
        return bilibiliClient.getAllEmoji();
    }

    /**
     * 获取emoji图片
     */
    @GetMapping("/emojiDetail")
    public Result<JsonNode> emojiDetail(@RequestParam("id") String id) {
        JsonNode emojiDetail = bilibiliClient.getEmojiDetail(id);
        return Result.ok("ok", emojiDetail);
    }

    /**
     * 下载审核未通过
     */
    @GetMapping("/download")
    public Result<String> download(@RequestParam("bvid") String bvid,
                                   @RequestParam("cid") String cid,
                                   @RequestParam(value = "id", required = false) String id) {
        String url = bilibiliClient.getAudioUrlSimple(bvid, cid);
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
        SimpleVideoInfo simpleVideoInfo = bilibiliClient.getSimpleVideoInfoByBvidOrUrl(bvid);
        bvid = simpleVideoInfo.getBvid();
        String url = bilibiliClient.getAudioUrlSimple(bvid, cid);
        if (StrUtil.isNotBlank(id)) {
            UploadDetail byId = Db.getById(Long.parseLong(id), UploadDetail.class);
            byId.setInstanceId(byId.getInstanceId() + 1);
            Db.updateById(byId);
        }
        return switch (type) {
            case "m4a" -> {
                Map<String, String> m4aBest = bilibiliClient.getM4aBest(bvid, cid);
                yield Result.ok(m4aBest.get("quality"), m4aBest.get("url"));
            }
            case "mp4" -> {
                Map<String, String> mp4Best = bilibiliClient.getMp4Best(bvid, cid, false);
                yield Result.ok(mp4Best.get("quality"), mp4Best.get("url"));
            }
            case "flv" -> {
                Map<String, String> flvBest = bilibiliClient.getFlvBest(bvid, cid);
                yield Result.ok(flvBest.get("quality"), flvBest.get("url"));
            }
            case "h5" -> {
                Map<String, String> mp4Best = bilibiliClient.getMp4Best(bvid, cid, true);
                yield Result.ok(mp4Best.get("quality"), mp4Best.get("url"));
            }
            default -> Result.ok("ok", url);
        };
    }

}
