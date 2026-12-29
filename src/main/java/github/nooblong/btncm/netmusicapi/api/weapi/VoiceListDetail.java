package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;

import java.util.Map;

public class VoiceListDetail extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("id", (String) queryMap.get("voiceListId"));
    }

    @Override
    public String getUrl() {
        return "/api/voice/workbench/voicelist/detail";
    }
}
