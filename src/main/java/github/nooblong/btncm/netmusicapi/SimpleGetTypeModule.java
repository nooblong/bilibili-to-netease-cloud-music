package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.utils.OkUtil;
import okhttp3.OkHttpClient;

import java.util.Map;

/**
 * 网易云简单的get请求
 */
public abstract class SimpleGetTypeModule implements BaseModule {

    @Override
    public JsonNode execute(JsonNode paramNode, Map<String, String> headerMap, OkHttpClient client) {
        JsonNode jsonNode = OkUtil.getJsonResponse(OkUtil.get(getUrl(), headerMap), client);
        postProcess(jsonNode);
        return jsonNode;
    }

    @Override
    public boolean customExecute() {
        return true;
    }

    @Override
    public String getType() {
        return null;
    }

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {

    }

    @Override
    public abstract String getUrl();

    @Override
    public String getMethod() {
        return "GET";
    }
}
