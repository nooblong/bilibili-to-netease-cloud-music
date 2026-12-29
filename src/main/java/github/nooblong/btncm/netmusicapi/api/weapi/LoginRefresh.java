package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;

import java.util.Map;

public class LoginRefresh extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
    }

    @Override
    public String getUrl() {
        return "/api/login/token/refresh";
    }
}
