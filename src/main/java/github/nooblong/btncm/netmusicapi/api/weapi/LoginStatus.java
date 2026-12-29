package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class LoginStatus extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {

    }

    @Override
    public String getUrl() {
        return "/api/w/nuser/account/get";
    }

}
