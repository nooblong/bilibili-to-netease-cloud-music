package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class VoiceListSearch extends SimpleEApiModule {
    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("fee", "-1");
        node.put("limit", queryMap.get("limit") != null ? String.valueOf(queryMap.get("limit")) : "200");
        node.put("offset", queryMap.get("offset") != null ? String.valueOf(queryMap.get("offset")) : "0");
        node.put("podcastName", queryMap.get("podcastName") != null ? String.valueOf(queryMap.get("podcastName")) : "");
    }

    @Override
    public String getUrl() {
        return "/api/voice/workbench/voicelist/search";
    }
}
