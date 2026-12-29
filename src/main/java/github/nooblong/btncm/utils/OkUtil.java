package github.nooblong.btncm.utils;

import cn.hutool.core.util.XmlUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import okio.BufferedSink;
import okio.Okio;
import okio.Source;
import org.w3c.dom.Document;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * http发送工具
 */
@Slf4j
public class OkUtil {

    private static final Boolean LOG_REQUEST = false;

    public static String anonymousToken = "1f5fa7b6a6a9f81a11886e5186fde7fb74afecc68539838b34fd4c1fc57b40cc4b7f5273fc3921d1f66807bb86d2c6cb1366ed0860abc362e189299846f5e4182c0190c476579d923324751bcc9aaf44c3061cd18d77b7a0";
    public static final String MOBILE_AGENT = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Mobile/15E148 Safari/604.1";
    public static final String PC_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0";
    public static final String WEAPI_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/116.0.0.0 Safari/537.36 Edg/116.0.1938.69";
    public static final String LINUX_API_AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/60.0.3112.90 Safari/537.36";

    public static Headers justAddHeaders(Map<String, String> header) {
        Headers.Builder builder = new Headers.Builder();
        header.forEach(builder::set);
        return builder.build();
    }

    @SafeVarargs
    public static JsonNode getJsonResponse(Request request, OkHttpClient client, Consumer<Response>... peeks) {
        try (Response response = client.newCall(request).execute()) {
            for (Consumer<Response> peek : peeks) {
                peek.accept(response);
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            String s = body.string();
            if (LOG_REQUEST) {
                log.info("response(code:{}): {}", response.code(), s.substring(0, Math.min(s.length(), 500)));
            }
            return new ObjectMapper().readTree(s);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @SafeVarargs
    public static JsonNode getJsonResponseWithHeader(Request request, OkHttpClient client, Consumer<Response>... peeks) {
        try (Response response = client.newCall(request).execute()) {
            for (Consumer<Response> peek : peeks) {
                peek.accept(response);
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            String s = body.string();
            Map<String, List<String>> headerMap = response.headers().toMultimap();
            JsonNode readTree = new ObjectMapper().readTree(s);
            ObjectNode jsonNode;
            if (readTree.isObject()) {
                jsonNode = (ObjectNode) readTree;
            } else {
                jsonNode = new ObjectMapper().createObjectNode();
            }
            headerMap.forEach((key, value) -> jsonNode.put(key, value.get(0)));
            if (LOG_REQUEST) {
                log.info("response(code:{}): {}", response.code(), s.substring(0, Math.min(s.length(), 500)));
            }
            return jsonNode;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @SafeVarargs
    public static Document getXmlResponse(Request request, OkHttpClient client, Consumer<Response>... peeks) {
        try (Response response = client.newCall(request).execute()) {
            for (Consumer<Response> peek : peeks) {
                peek.accept(response);
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            String s = body.string();
            if (LOG_REQUEST) {
                log.info("response(code:{}): {}", response.code(), s);
            }
            String cleaned = XmlUtil.cleanInvalid(s);
            return XmlUtil.parseXml(cleaned);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static String getStringResponse(Request request, OkHttpClient client) {
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (body == null) {
                throw new RuntimeException("响应体为空");
            }
            String s = body.string();
            if (LOG_REQUEST) {
                log.info("response(code:{}): {}", response.code(), s.substring(0, Math.min(s.length(), 500)));
            }
            return s;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static Request get(String url, Map<String, String> params) {
        HttpUrl.Builder builder = Objects.requireNonNull(HttpUrl.parse(url)).newBuilder();
        params.forEach(builder::addQueryParameter);
        Request request = new Request.Builder().url(builder.build()).get().build();
        if (LOG_REQUEST) {
            log.info("GET: {}", request);
        }
        return request;
    }

    public static Request get(String url, Map<String, String> params, Map<String, String> headers) {
        HttpUrl.Builder builder = Objects.requireNonNull(HttpUrl.parse(url)).newBuilder();
        params.forEach(builder::addQueryParameter);
        Request request = new Request.Builder().url(builder.build()).headers(justAddHeaders(headers)).get().build();
        if (LOG_REQUEST) {
            log.info("GET: {}", request);
        }
        return request;
    }

    public static Request post(String body, String contentType, String url, Map<String, String> header, String method) {
        RequestBody requestBody = RequestBody.create(MediaType.parse(contentType), body);
        Request request = new Request.Builder().url(url)
                .method(method.toUpperCase(), requestBody)
                .headers(justAddHeaders(header))
                .build();
        if (LOG_REQUEST) {
            log.info("POST: {}", request);
        }
        return request;
    }

    public static RequestBody createRequestBody(MediaType mediaType, InputStream inputStream, long contentLength) {
        return new RequestBody() {
            @Override
            public MediaType contentType() {
                return mediaType;
            }

            @Override
            public long contentLength() {
                return contentLength;
            }

            @Override
            public void writeTo(BufferedSink sink) throws IOException {
                try (Source source = Okio.source(inputStream)) {
                    sink.writeAll(source);
                }
            }
        };
    }

}
