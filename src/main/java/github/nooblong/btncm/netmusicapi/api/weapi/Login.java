package github.nooblong.btncm.netmusicapi.api.weapi;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.netmusicapi.SimpleEApiModule;
import github.nooblong.btncm.utils.CryptoUtil;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 邮箱登录
 */
@Service
public class Login extends SimpleEApiModule {

    @Override
    public void genParams(ObjectNode node, Map<String, Object> queryMap) {
        node.put("type", "0");
        node.put("https", "true");
        node.put("username", (String) queryMap.get("email"));
        String password = StrUtil.nullToDefault((String) queryMap.get("md5_password"), CryptoUtil.getMd5((String) queryMap.get("password")));
        node.put("password", password);
        node.put("rememberLogin", "true");
    }

    @Override
    public String getUrl() {
        return "/api/w/login";
    }
}
