package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class VoiceRemove extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
//        node.put("csrf_token", "e76e7e09a2b8314443848b3b21a53e9b");
        node.put("voiceIds", "[" + queryMap.get("voiceIds") + "]");
//        ObjectMapper objectMapper = new ObjectMapper();
//        ArrayNode arrayNode = objectMapper.createArrayNode();
//        arrayNode.add((Long) queryMap.get("voiceIds"));
//        node.set("voiceIds", arrayNode);
        node.put("voiceListId", (Long) queryMap.get("voiceListId"));
        // csrf_token:"e76e7e09a2b8314443848b3b21a53e9b"
        // voiceIds:"[2531835161]"
        // voiceListId:996002302
    }

    @Override
    public String getUrl() {
        return "/api/content/voicelist/remove/voice";
    }
}
