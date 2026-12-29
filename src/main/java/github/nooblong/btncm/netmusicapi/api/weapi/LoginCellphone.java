package github.nooblong.btncm.netmusicapi.api.weapi;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleWeApiModule;
import github.nooblong.btncm.utils.CryptoUtil;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 手机登录
 */
@Service
public class LoginCellphone extends SimpleWeApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("type", "1");
        node.put("https", "true");
        node.put("phone", (String) queryMap.get("phone"));
        node.put("countrycode", StrUtil.nullToDefault((String) queryMap.get("countrycode"), "86"));
        Object captcha = queryMap.get("captcha");
        boolean hasCaptcha = captcha != null && StrUtil.isNotBlank(String.valueOf(captcha));
        if (hasCaptcha) {
            node.put("captcha", String.valueOf(captcha));
        }
        node.put("remember", "true");
        node.put("secureCaptcha", queryMap.get("sca") != null ? String.valueOf(queryMap.get("sca")) : "");
        if (hasCaptcha) {
            node.put("captcha", String.valueOf(captcha));
        } else {
            String password = StrUtil.nullToDefault((String) queryMap.get("md5_password"), CryptoUtil.getMd5((String) queryMap.get("password")));
            node.put("password", password);
        }
    }

    @Override
    public String getUrl() {
        return "/api/w/login/cellphone";
    }
}
