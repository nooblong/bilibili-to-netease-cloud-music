package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 网易云接口请求执行核心，对应 bilibiliapi 中的 BilibiliApi。
 */
public class NetMusicApi {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }

    /**
     * 执行一个接口模块
     */
    public JsonNode execute(BaseModule module, Map<String, Object> queryMap, NetMusicContext context) {
        Map<String, Object> params = queryMap == null ? new LinkedHashMap<>() : queryMap;
        ObjectNode paramNode = objectMapper.createObjectNode();
        module.genParams(paramNode, params);
        Map<String, String> headerMap = new LinkedHashMap<>();
        module.genHeader(headerMap);

        JsonNode result;
        if (module.customExecute()) {
            result = module.execute(paramNode, headerMap, context.getClient());
        } else {
            result = NeteaseRequest.execute(module, paramNode, headerMap, params, context.getCookies(), context.getClient());
        }
        module.postProcess(result);
        return result;
    }
}
