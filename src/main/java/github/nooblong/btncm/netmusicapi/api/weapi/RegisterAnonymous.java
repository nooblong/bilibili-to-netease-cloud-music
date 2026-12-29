package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.NeteaseRequest;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@Service
public class RegisterAnonymous extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        String deviceId = NeteaseRequest.generateDeviceId();
        NeteaseRequest.setGlobalDeviceId(deviceId);
        String encodedId = Base64.getEncoder().encodeToString(
                (deviceId + " " + NeteaseRequest.cloudmusicDllEncodeId(deviceId)).getBytes(StandardCharsets.UTF_8));
        node.put("username", encodedId);
    }

    @Override
    public String getUrl() {
        return "/api/register/anonimous";
    }
}
