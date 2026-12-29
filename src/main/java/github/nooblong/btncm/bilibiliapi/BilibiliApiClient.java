package github.nooblong.btncm.bilibiliapi;

import org.springframework.stereotype.Component;

/**
 * bilibiliapi 包统一入口，聚合各模块 API
 */
@Component
public class BilibiliApiClient {
    private final BilibiliApi api;
    private final VideoApi video;
    private final UserApi user;
    private final FavoriteListApi favoriteList;
    private final ChannelSeriesApi channelSeries;
    private final EmojiApi emoji;
    private final LoginApi login;
    private final CredentialApi credential;

    public BilibiliApiClient() {
        this(new BilibiliApi());
    }

    public BilibiliApiClient(BilibiliApi api) {
        this.api = api;
        this.video = new VideoApi(api);
        this.user = new UserApi(api, new WebIdFetcher(api));
        this.favoriteList = new FavoriteListApi(api);
        this.channelSeries = new ChannelSeriesApi(api);
        this.emoji = new EmojiApi(api);
        this.login = new LoginApi(api);
        this.credential = new CredentialApi(api);
    }

    public BilibiliApi getApi() {
        return api;
    }

    public VideoApi video() {
        return video;
    }

    public UserApi user() {
        return user;
    }

    public FavoriteListApi favoriteList() {
        return favoriteList;
    }

    public ChannelSeriesApi channelSeries() {
        return channelSeries;
    }

    public EmojiApi emoji() {
        return emoji;
    }

    public LoginApi login() {
        return login;
    }

    public CredentialApi credential() {
        return credential;
    }
}
