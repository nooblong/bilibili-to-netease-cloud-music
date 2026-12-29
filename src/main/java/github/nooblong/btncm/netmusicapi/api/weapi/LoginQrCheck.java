package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@Slf4j
public class LoginQrCheck extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("key", (String) queryMap.get("key"));
        node.put("type", 3);
    }

    @Override
    public String getUrl() {
        return "/api/login/qrcode/client/login";
    }

}
