package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import github.nooblong.btncm.netmusicapi.api.get.LoginQrCreate;
import github.nooblong.btncm.netmusicapi.api.weapi.AudioProgramTrans;
import github.nooblong.btncm.netmusicapi.api.weapi.AudioUpdate;
import github.nooblong.btncm.netmusicapi.api.weapi.CaptchaSend;
import github.nooblong.btncm.netmusicapi.api.weapi.CaptchaVerify;
import github.nooblong.btncm.netmusicapi.api.weapi.DjDetail;
import github.nooblong.btncm.netmusicapi.api.weapi.DjProgram;
import github.nooblong.btncm.netmusicapi.api.weapi.DjProgramDetail;
import github.nooblong.btncm.netmusicapi.api.weapi.Login;
import github.nooblong.btncm.netmusicapi.api.weapi.LoginCellphone;
import github.nooblong.btncm.netmusicapi.api.weapi.LoginQrCheck;
import github.nooblong.btncm.netmusicapi.api.weapi.LoginQrKey;
import github.nooblong.btncm.netmusicapi.api.weapi.LoginRefresh;
import github.nooblong.btncm.netmusicapi.api.weapi.LoginStatus;
import github.nooblong.btncm.netmusicapi.api.weapi.RegisterAnonymous;
import github.nooblong.btncm.netmusicapi.api.weapi.VoiceDetail;
import github.nooblong.btncm.netmusicapi.api.weapi.VoiceList;
import github.nooblong.btncm.netmusicapi.api.weapi.VoiceListDetail;
import github.nooblong.btncm.netmusicapi.api.weapi.VoiceListSearch;
import github.nooblong.btncm.netmusicapi.api.weapi.VoiceRemove;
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
    private final LoginQrCreate loginQrCreate;
    private final Login login;
    private final LoginCellphone loginCellphone;
    private final LoginQrCheck loginQrCheck;
    private final LoginQrKey loginQrKey;
    private final LoginRefresh loginRefresh;
    private final LoginStatus loginStatus;
    private final RegisterAnonymous registerAnonymous;
    private final CaptchaSend captchaSend;
    private final CaptchaVerify captchaVerify;
    private final DjDetail djDetail;
    private final DjProgram djProgram;
    private final DjProgramDetail djProgramDetail;
    private final AudioProgramTrans audioProgramTrans;
    private final AudioUpdate audioUpdate;
    private final VoiceDetail voiceDetail;
    private final VoiceList voiceList;
    private final VoiceListDetail voiceListDetail;
    private final VoiceListSearch voiceListSearch;
    private final VoiceRemove voiceRemove;

    public NetMusicApiClient() {
        this(new NetMusicApi());
    }

    public NetMusicApiClient(NetMusicApi api) {
        this.api = api;
        this.audioUpload = new AudioUpload(api);
        this.imageUpload = new ImageUpload(api);
        this.loginQrCreate = new LoginQrCreate();
        this.login = new Login();
        this.loginCellphone = new LoginCellphone();
        this.loginQrCheck = new LoginQrCheck();
        this.loginQrKey = new LoginQrKey();
        this.loginRefresh = new LoginRefresh();
        this.loginStatus = new LoginStatus();
        this.registerAnonymous = new RegisterAnonymous();
        this.captchaSend = new CaptchaSend();
        this.captchaVerify = new CaptchaVerify();
        this.djDetail = new DjDetail();
        this.djProgram = new DjProgram();
        this.djProgramDetail = new DjProgramDetail();
        this.audioProgramTrans = new AudioProgramTrans();
        this.audioUpdate = new AudioUpdate();
        this.voiceDetail = new VoiceDetail();
        this.voiceList = new VoiceList();
        this.voiceListDetail = new VoiceListDetail();
        this.voiceListSearch = new VoiceListSearch();
        this.voiceRemove = new VoiceRemove();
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

    public LoginQrCreate loginQrCreate() {
        return loginQrCreate;
    }

    public Login login() {
        return login;
    }

    public LoginCellphone loginCellphone() {
        return loginCellphone;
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

    public CaptchaSend captchaSend() {
        return captchaSend;
    }

    public CaptchaVerify captchaVerify() {
        return captchaVerify;
    }

    public DjDetail djDetail() {
        return djDetail;
    }

    public DjProgram djProgram() {
        return djProgram;
    }

    public DjProgramDetail djProgramDetail() {
        return djProgramDetail;
    }

    public AudioProgramTrans audioProgramTrans() {
        return audioProgramTrans;
    }

    public AudioUpdate audioUpdate() {
        return audioUpdate;
    }

    public VoiceDetail voiceDetail() {
        return voiceDetail;
    }

    public VoiceList voiceList() {
        return voiceList;
    }

    public VoiceListDetail voiceListDetail() {
        return voiceListDetail;
    }

    public VoiceListSearch voiceListSearch() {
        return voiceListSearch;
    }

    public VoiceRemove voiceRemove() {
        return voiceRemove;
    }
}
