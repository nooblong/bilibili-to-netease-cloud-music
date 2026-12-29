package github.nooblong.btncm.netmusicapi.api.weapi;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CaptchaVerify extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        String ctcode = (String) queryMap.get("ctcode");
        if (StrUtil.isBlank(ctcode)) {
            ctcode = (String) queryMap.get("countrycode");
        }
        node.put("ctcode", StrUtil.nullToDefault(ctcode, "86"));
        node.put("cellphone", (String) queryMap.get("phone"));
        node.put("captcha", (String) queryMap.get("captcha"));
    }

    @Override
    public String getUrl() {
        return "/api/sms/captcha/verify";
    }
}
