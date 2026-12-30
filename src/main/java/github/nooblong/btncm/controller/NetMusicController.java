package github.nooblong.btncm.controller;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import com.fasterxml.jackson.databind.JsonNode;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.CommonUtil;
import github.nooblong.btncm.utils.JwtUtil;
import github.nooblong.btncm.entity.QrResponse;
import github.nooblong.btncm.netmusic.NetMusicClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 网易云音乐接口
 */
@RestController
@RequestMapping("/netmusic")
@Slf4j
public class NetMusicController {

    final NetMusicClient netMusicClient;
    final IUserService userService;

    public NetMusicController(NetMusicClient netMusicClient, IUserService userService) {
        this.netMusicClient = netMusicClient;
        this.userService = userService;
    }

    /**
     * 登录状态
     */
    @GetMapping("/loginStatus")
    public Result<JsonNode> getloginStatus() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        JsonNode loginStatus = netMusicClient.loginStatus(sysUser.getId());
        return Result.ok("ok", loginStatus);
    }

    /**
     * 设置网易云cookie
     */
    @PostMapping("/setNetCookie")
    public Result<JsonNode> setNetCookie(@RequestBody JsonNode json) {
        SysUser sysUser = JwtUtil.verifierFromContext();
        String cookie = json.toString();
        Map<String, String> map = CommonUtil.convertJsonToMap(cookie);
        userService.updateNeteaseCookieByCookieMap(sysUser.getId(), map);
        JsonNode loginStatus = netMusicClient.loginStatus(sysUser.getId());
        return Result.ok("ok", loginStatus);
    }

    /**
     * 获取登录二维码（参考 login_qr_key.js + login_qr_create.js，默认 platform=pc）
     */
    @GetMapping("/getQrCode")
    public Result<QrResponse> getQrCode() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        JsonNode loginQrKey = netMusicClient.loginQrKey(sysUser.getId());
        if (loginQrKey == null || !loginQrKey.hasNonNull("unikey") || StrUtil.isBlank(loginQrKey.get("unikey").asText())) {
            log.warn("获取网易云扫码 unikey 失败: {}", loginQrKey);
            return Result.fail("获取登录二维码失败");
        }
        String unikey = loginQrKey.get("unikey").asText();
        // 参考 login_qr_create.js：platform 默认 pc，不追加 chainId；仅 web 平台才追加
        String qrUrl = "https://music.163.com/login?codekey=" + unikey;
        BufferedImage generate = QrCodeUtil.generate(qrUrl, 300, 300);
        QrResponse qrResponse = new QrResponse();
        qrResponse.setImage(bufferedImageToBase64(generate));
        qrResponse.setUniqueKey(unikey);
        return Result.ok("ok", qrResponse);
    }

    /**
     * 轮询扫码状态（参考 login_qr_check.js）
     * 800 二维码过期；801 等待扫码；802 已扫码待确认；803 登录成功并写入 Cookie
     */
    @GetMapping("/checkQrCode")
    public Result<JsonNode> checkQrCode(@RequestParam("key") String key) {
        SysUser sysUser = JwtUtil.verifierFromContext();
        if (StrUtil.isBlank(key)) {
            return Result.fail("二维码标识不能为空");
        }
        JsonNode result = netMusicClient.loginQrCheck(key, sysUser.getId());
        return Result.ok("ok", result);
    }

    /**
     * 获取当前用户网易云 Cookie 过期时间
     */
    @GetMapping("/getCookieExpire")
    public Result<Map<String, Object>> getCookieExpire() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        return Result.ok("ok", buildCookieExpireInfo(sysUser.getId()));
    }

    /**
     * 主动刷新网易云 Cookie（调用 login/token/refresh），并更新过期时间
     */
    @PostMapping("/refreshCookie")
    public Result<Map<String, Object>> refreshCookie() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        if (userService.getNeteaseCookieMap(sysUser.getId()).isEmpty()) {
            return Result.fail("尚未绑定网易云 Cookie");
        }
        try {
            JsonNode result = netMusicClient.loginRefresh(sysUser.getId());
            int code = result == null ? -1 : result.path("code").asInt(-1);
            if (code != 200) {
                log.warn("刷新网易云Cookie失败, 用户id: {}, 响应: {}", sysUser.getId(), result);
                return Result.fail("刷新失败，Cookie 可能已失效，请重新登录网易云");
            }
            Map<String, Object> data = buildCookieExpireInfo(sysUser.getId());
            String message = data.get("expireAt") == null ? "刷新成功，但未获取到过期时间" : "Cookie 刷新成功";
            return Result.ok(message, data);
        } catch (Exception e) {
            log.error("刷新网易云Cookie异常, 用户id: {}", sysUser.getId(), e);
            return Result.fail("刷新 Cookie 失败，请稍后重试");
        }
    }

    private Map<String, Object> buildCookieExpireInfo(Long userId) {
        Long expireAt = userService.getNeteaseCookieExpireAt(userId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("expireAt", expireAt);
        data.put("expired", expireAt != null && expireAt <= System.currentTimeMillis());
        return data;
    }

    /**
     * BufferedImage 编码转换为 base64
     */
    public static String bufferedImageToBase64(BufferedImage bufferedImage) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();//io流
        try {
            ImageIO.write(bufferedImage, "png", baos);//写入流中
        } catch (IOException e) {
            log.error("二维码图片编码失败", e);
        }
        byte[] bytes = baos.toByteArray();//转换成字节
        String pngBase64 = Base64.encode(bytes);//转换成base64串
        pngBase64 = pngBase64.replaceAll("\n", "").replaceAll("\r", "");//删除 \r\n
        return "data:image/png;base64," + pngBase64;
    }

}
