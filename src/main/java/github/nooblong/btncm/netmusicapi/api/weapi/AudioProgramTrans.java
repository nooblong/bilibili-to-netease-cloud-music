package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AudioProgramTrans extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("limit", queryMap.get("limit") != null ? String.valueOf(queryMap.get("limit")) : "200");
        node.put("offset", queryMap.get("offset") != null ? String.valueOf(queryMap.get("offset")) : "0");
        node.put("radioId", queryMap.get("radioId") != null ? String.valueOf(queryMap.get("radioId")) : null);
        node.put("programId", queryMap.get("programId") != null ? String.valueOf(queryMap.get("programId")) : "0");
        node.put("position", queryMap.get("position") != null ? String.valueOf(queryMap.get("position")) : "1");
    }

    @Override
    public String getUrl() {
        return "/api/voice/workbench/radio/program/trans";
    }
}
