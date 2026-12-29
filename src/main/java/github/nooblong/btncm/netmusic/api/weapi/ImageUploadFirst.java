package github.nooblong.btncm.netmusic.api.weapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusic.SimpleWeApiModule;
import github.nooblong.btncm.utils.OkUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.util.Map;

@Slf4j
@Service
@Scope("prototype")
public class ImageUploadFirst extends SimpleWeApiModule {

    private String token;
    private String objectKey;
    private InputStream inputStream;
    private long length;

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        this.token = (String) queryMap.get("token");
        this.objectKey = ((String) queryMap.get("objectKey")).replace("/", "%2F");
        node.put("token", (String) queryMap.get("token"));
        node.put("objectKey", ((String) queryMap.get("objectKey")));
        node.put("bucket", (String) queryMap.get("bucket"));
        node.put("docId", (String) queryMap.get("docId"));
        // param
        String path = (String) queryMap.get("imagePath");
        try {
            File file = Paths.get(path).toFile();
            inputStream = new FileInputStream(file);
            length = file.length();
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean customExecute() {
        return true;
    }

    @Override
    public void genHeader(Map<String, String> headerMap) {
        headerMap.put("x-nos-token", token);
        headerMap.put("Content-Type", "image/jpeg");
    }

    @Override
    public JsonNode execute(JsonNode paramNode, Map<String, String> headerMap, OkHttpClient client) {
        ObjectMapper objectMapper = new ObjectMapper();
        Request request = new Request.Builder()
                .url("https://nosup-hz1.127.net/yyimgs/" + objectKey + "?offset=0&complete=true&version=1.0")
                .headers(OkUtil.justAddHeaders(headerMap))
                .post(OkUtil.createRequestBody(MediaType.parse("image/jpeg"), inputStream, length))
                .build();
        JsonNode jsonResponse = OkUtil.getJsonResponse(request, client);
        assert jsonResponse != null;
        return objectMapper.createObjectNode();
    }

    @Override
    public String getUrl() {
        return "https://ymusic.nos-hz.163yun.com/" + objectKey + "?uploads";
    }
}
