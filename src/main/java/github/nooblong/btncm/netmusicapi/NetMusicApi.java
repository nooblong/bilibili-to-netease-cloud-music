package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import okhttp3.Cookie;
import okhttp3.OkHttpClient;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 网易云接口统一入口。
 * <p>
 * 所有接口的固定参数在各自实现类内部写死，动态参数通过方法参数传入；
 * 需要回写数据库的响应 Cookie 通过回调函数返回。
 * 本类不依赖 Spring，可单独作为库使用。
 */
public final class NetMusicApi {

    private final NeteaseHttp http;

    public NetMusicApi() {
        this(null);
    }

    public NetMusicApi(OkHttpClient client) {
        this.http = new NeteaseHttp(client);
    }

    // ------------------------------ 登录相关 ------------------------------

    /**
     * 获取登录状态
     *
     * @param cookies 用户 Cookie，可为 null
     */
    public JsonNode loginStatus(Map<String, String> cookies) {
        return LoginStatusApi.request(http, cookies);
    }

    /**
     * 获取登录二维码 unikey
     *
     * @param cookies 用户 Cookie，可为 null
     */
    public JsonNode loginQrKey(Map<String, String> cookies) {
        return LoginQrKeyApi.request(http, cookies);
    }

    /**
     * 轮询扫码状态；扫码登录成功（code=803）时通过 onLoginSuccess 回调返回响应 Cookie
     *
     * @param key            二维码 key
     * @param cookies        用户 Cookie，可为 null
     * @param onLoginSuccess 登录成功时的 Cookie 回调，可为 null
     */
    public JsonNode loginQrCheck(String key, Map<String, String> cookies,
                                 Consumer<List<Cookie>> onLoginSuccess) {
        return LoginQrCheckApi.request(http, key, cookies, onLoginSuccess);
    }

    /**
     * 刷新登录 Cookie，并通过 onCookies 回调返回响应 Cookie
     *
     * @param cookies   用户 Cookie，可为 null
     * @param onCookies 响应 Cookie 回调，可为 null
     */
    public JsonNode loginRefresh(Map<String, String> cookies, Consumer<List<Cookie>> onCookies) {
        return LoginRefreshApi.request(http, cookies, onCookies);
    }

    /**
     * 匿名注册并更新内部游客 token，响应 Cookie 通过 onCookies 回调返回
     *
     * @param cookies   用户 Cookie，可为 null
     * @param onCookies 响应 Cookie 回调，可为 null
     */
    public JsonNode registerAnonymous(Map<String, String> cookies, Consumer<List<Cookie>> onCookies) {
        return RegisterAnonymousApi.request(http, cookies, onCookies);
    }

    // ------------------------------ 声音 / 播客 ------------------------------

    /**
     * 获取声音详情
     *
     * @param id      声音 id
     * @param cookies 用户 Cookie
     */
    public JsonNode voiceDetail(String id, Map<String, String> cookies) {
        return VoiceDetailApi.request(http, id, cookies);
    }

    /**
     * 获取播客详情
     *
     * @param voiceListId 播客 id
     * @param cookies     用户 Cookie
     */
    public JsonNode voiceListDetail(String voiceListId, Map<String, String> cookies) {
        return VoiceListDetailApi.request(http, voiceListId, cookies);
    }

    /**
     * 获取用户全部播客列表（默认 limit=200, offset=0, podcastName=""）
     *
     * @param cookies 用户 Cookie
     */
    public JsonNode voiceListSearch(Map<String, String> cookies) {
        return VoiceListSearchApi.request(http, "", 200, 0, cookies);
    }

    /**
     * 搜索播客
     *
     * @param podcastName 播客名称关键字
     * @param limit       每页数量
     * @param offset      偏移量
     * @param cookies     用户 Cookie
     */
    public JsonNode voiceListSearch(String podcastName, int limit, int offset, Map<String, String> cookies) {
        return VoiceListSearchApi.request(http, podcastName, limit, offset, cookies);
    }

    /**
     * 更新声音信息
     *
     * @param name             声音名称，为空时使用默认名称
     * @param description      声音简介，为空时使用默认简介
     * @param voiceListId      播客 id
     * @param coverImgId       封面图片 id
     * @param docId            音频 docId
     * @param categoryId       分类 id
     * @param secondCategoryId 二级分类 id
     * @param privacy          是否公开，字符串 true/false
     * @param cookies          用户 Cookie
     */
    public JsonNode audioUpdate(String name, String description, String voiceListId, String coverImgId,
                                String docId, String categoryId, String secondCategoryId, String privacy,
                                Map<String, String> cookies) {
        return AudioUpdateApi.request(http, name, description, voiceListId, coverImgId, docId,
                categoryId, secondCategoryId, privacy, cookies);
    }

    // ------------------------------ 上传 ------------------------------

    /**
     * 上传音频并发布，返回网易云声音 id
     *
     * @param ext              文件扩展名
     * @param uploadName       声音名称
     * @param path             音频文件路径
     * @param voiceListId      播客 id
     * @param coverImgId       封面图片 id
     * @param categoryId       分类 id
     * @param secondCategoryId 二级分类 id
     * @param description      声音简介
     * @param privacy          是否公开，字符串 true/false
     * @param cookies          用户 Cookie
     */
    public String uploadAudio(String ext, String uploadName, Path path, String voiceListId, String coverImgId,
                              String categoryId, String secondCategoryId, String description, String privacy,
                              Map<String, String> cookies) {
        return AudioUploadApi.upload(http, ext, uploadName, path, voiceListId, coverImgId,
                categoryId, secondCategoryId, description, privacy, cookies);
    }

    /**
     * 上传封面并裁剪，返回图片 id
     *
     * @param imagePath 图片路径
     * @param imgX      裁剪起点 X，为空时默认 0
     * @param imgY      裁剪起点 Y，为空时默认 0
     * @param size      裁剪尺寸，为空时默认 600
     * @param cookies   用户 Cookie
     */
    public String uploadImage(String imagePath, String imgX, String imgY, String size,
                              Map<String, String> cookies) {
        return ImageUploadApi.upload(http, imagePath, imgX, imgY, size, cookies);
    }
}
