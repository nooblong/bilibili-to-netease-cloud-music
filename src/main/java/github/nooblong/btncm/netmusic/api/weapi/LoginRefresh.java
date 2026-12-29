package github.nooblong.btncm.netmusic.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusic.SimpleEApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class LoginRefresh extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
    }

    @Override
    public String getUrl() {
        return "/api/login/token/refresh";
    }
}
