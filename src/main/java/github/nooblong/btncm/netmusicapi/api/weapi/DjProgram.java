package github.nooblong.btncm.netmusicapi.api.weapi;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 电台节目列表
 */
@Service
public class DjProgram extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("radioId", (String) queryMap.get("rid"));
        Object limit = queryMap.get("limit");
        if (limit != null && StrUtil.isNotBlank(String.valueOf(limit))) {
            node.put("limit", String.valueOf(limit));
        } else {
            node.put("limit", 30);
        }
        Object offset = queryMap.get("offset");
        if (offset != null && StrUtil.isNotBlank(String.valueOf(offset))) {
            node.put("offset", String.valueOf(offset));
        } else {
            node.put("offset", 0);
        }
        Object asc = queryMap.get("asc");
        if (asc instanceof Boolean b) {
            node.put("asc", b);
        } else if (asc == null) {
            node.put("asc", false);
        } else {
            String ascStr = String.valueOf(asc);
            if (ascStr.isEmpty()) {
                node.put("asc", "");
            } else {
                node.put("asc", "true".equals(ascStr) || "1".equals(ascStr));
            }
        }
    }

    @Override
    public String getUrl() {
        return "/api/dj/program/byradio";
    }
}
