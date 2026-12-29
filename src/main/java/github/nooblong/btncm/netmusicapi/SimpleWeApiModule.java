package github.nooblong.btncm.netmusicapi;

/**
 * 网易云 weapi 请求模块
 */
public abstract class SimpleWeApiModule implements BaseModule {

    @Override
    public String getType() {
        return "weapi";
    }

    @Override
    public String getMethod() {
        return "POST";
    }

    @Override
    public abstract String getUrl();
}
