package github.nooblong.btncm.netmusicapi.api.weapi;

import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 电台节目详情
 */
@Service
public class DjProgramDetail extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        Object id = queryMap.get("id");
        if (id instanceof Number n) {
            node.put("id", n.longValue());
        } else if (id != null) {
            node.put("id", String.valueOf(id));
        }
    }

    @Override
    public String getUrl() {
        return "/api/dj/program/detail";
    }
}
