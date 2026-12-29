package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import github.nooblong.btncm.netmusicapi.api.weapi.*;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * netmusicapi 包统一入口，聚合各模块 API。
 * 每个具体接口不再是 Spring Bean，仅此聚合类注册为 Bean。
 */
@Component
public class NetMusicApiClient {

    private final NetMusicApi api;
    private final AudioUpload audioUpload;
    private final ImageUpload imageUpload;
    private final LoginQrCheck loginQrCheck;
    private final LoginQrKey loginQrKey;
    private final LoginRefresh loginRefresh;
    private final LoginStatus loginStatus;
    private final RegisterAnonymous registerAnonymous;
    private final VoiceDetail voiceDetail;
    private final VoiceListDetail voiceListDetail;
    private final VoiceListSearch voiceListSearch;
    private final AudioUpdate audioUpdate;

    public NetMusicApiClient() {
        this(new NetMusicApi());
    }

    public NetMusicApiClient(NetMusicApi api) {
        this.api = api;
        this.audioUpload = new AudioUpload(api);
        this.imageUpload = new ImageUpload(api);
        this.loginQrCheck = new LoginQrCheck();
        this.loginQrKey = new LoginQrKey();
        this.loginRefresh = new LoginRefresh();
        this.loginStatus = new LoginStatus();
        this.registerAnonymous = new RegisterAnonymous();
        this.voiceDetail = new VoiceDetail();
        this.voiceListDetail = new VoiceListDetail();
        this.voiceListSearch = new VoiceListSearch();
        this.audioUpdate = new AudioUpdate();
    }

    public NetMusicApi getApi() {
        return api;
    }

    public JsonNode execute(BaseModule module, Map<String, Object> queryMap, NetMusicContext context) {
        return api.execute(module, queryMap, context);
    }

    public AudioUpload audioUpload() {
        return audioUpload;
    }

    public ImageUpload imageUpload() {
        return imageUpload;
    }

    public LoginQrCheck loginQrCheck() {
        return loginQrCheck;
    }

    public LoginQrKey loginQrKey() {
        return loginQrKey;
    }

    public LoginRefresh loginRefresh() {
        return loginRefresh;
    }

    public LoginStatus loginStatus() {
        return loginStatus;
    }

    public RegisterAnonymous registerAnonymous() {
        return registerAnonymous;
    }

    public VoiceDetail voiceDetail() {
        return voiceDetail;
    }

    public VoiceListDetail voiceListDetail() {
        return voiceListDetail;
    }

    public VoiceListSearch voiceListSearch() {
        return voiceListSearch;
    }

    public AudioUpdate audioUpdate() {
        return audioUpdate;
    }
}
