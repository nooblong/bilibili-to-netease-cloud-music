package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 电台详情
 */
@Service
public class DjDetail extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("id", (String) queryMap.get("rid"));
    }

    @Override
    public String getUrl() {
        return "/api/djradio/v2/get";
    }
}
