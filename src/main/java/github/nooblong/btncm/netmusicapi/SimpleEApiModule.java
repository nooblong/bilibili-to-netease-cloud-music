package github.nooblong.btncm.netmusicapi;

/**
 * 网易云 eapi 请求模块（netease-js-api 默认加密方式）
 */
public abstract class SimpleEApiModule implements BaseModule {

    @Override
    public String getType() {
        return "eapi";
    }

    @Override
    public String getMethod() {
        return "POST";
    }

    @Override
    public abstract String getUrl();
}
