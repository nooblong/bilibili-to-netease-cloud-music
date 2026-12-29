package github.nooblong.btncm.netmusicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.OkHttpClient;

import java.util.Map;

/**
 * 每个网易云接口实现这个
 */
public interface BaseModule {

    /**
     * 请求需要附带的参数
     */
    void genParams(ObjectNode node, Map<String, Object> queryMap);

    /**
     * 请求需要附带的 header（对应 netease-js-api 模块的 options.headers）
     */
    default void genHeader(Map<String, String> headerMap) {
    }

    /**
     * 标准接口返回 /api/ 开头的接口路径，例如 /api/voice/workbench/voice/detail
     * 非标准接口（NOS 上传等）返回实际地址
     */
    String getUrl();

    /**
     * 请求类型（weapi、eapi）
     */
    default String getType() {
        return "eapi";
    }

    /**
     * 请求方法
     */
    default String getMethod() {
        return "POST";
    }

    /**
     * 请求后处理
     */
    default void postProcess(JsonNode response) {
    }

    /**
     * 是否走接口自己的直连请求（NOS 上传、图片裁剪等）
     */
    default boolean customExecute() {
        return false;
    }

    /**
     * 直连接口自行发送请求
     */
    default JsonNode execute(JsonNode paramNode, Map<String, String> headerMap, OkHttpClient client) {
        throw new UnsupportedOperationException("该接口未实现自定义请求: " + getClass().getName());
    }
}
