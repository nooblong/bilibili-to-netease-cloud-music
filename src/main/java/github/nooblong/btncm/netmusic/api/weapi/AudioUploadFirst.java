package github.nooblong.btncm.netmusic.api.weapi;

import cn.hutool.core.util.XmlUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusic.SimpleWeApiModule;
import github.nooblong.btncm.utils.OkUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;

import java.util.Map;

@Slf4j
@Service
@Scope("prototype")
public class AudioUploadFirst extends SimpleWeApiModule {

    private String token;
    private String objectKey;

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        this.token = (String) queryMap.get("token");
        this.objectKey = ((String) queryMap.get("objectKey")).replace("/", "%2F");
        node.put("token", (String) queryMap.get("token"));
        node.put("objectKey", ((String) queryMap.get("objectKey")));
        node.put("bucket", (String) queryMap.get("bucket"));
        node.put("docId", (String) queryMap.get("docId"));
    }

    @Override
    public boolean customExecute() {
        return true;
    }

    @Override
    public void genHeader(Map<String, String> headerMap) {
        headerMap.put("x-nos-token", token);
        headerMap.put("X-Nos-Meta-Content-Type", "audio/mpeg");
    }

    @Override
    public JsonNode execute(JsonNode paramNode, Map<String, String> headerMap, OkHttpClient client) {
        ObjectMapper objectMapper = new ObjectMapper();
        Request request = new Request.Builder()
                .url(getUrl())
                .headers(OkUtil.justAddHeaders(headerMap))
                .post(RequestBody.create(new byte[0], MediaType.parse("audio/mpeg")))
                .build();
        Document xmlResponse = OkUtil.getXmlResponse(request, client);
        //nos.netease.com/doc/NOS_User_Manual.pdf
        assert xmlResponse != null;
        String uploadId = XmlUtil.getRootElement(xmlResponse).getElementsByTagName("UploadId").item(0).getTextContent();
        if (uploadId == null) {
            throw new RuntimeException("post upload错误");
        }
        return objectMapper.createObjectNode().put("uploadId", uploadId);
    }

    @Override
    public String getUrl() {
        return "https://ymusic.nos-hz.163yun.com/" + objectKey + "?uploads";
    }
}
