package github.nooblong.btncm.bilibili;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.bilibiliapi.BilibiliApiClient;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.entity.ExpiringCache;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.service.IUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * B 站登录凭据（Cookie）统一管理 Bean。
 * <p>
 * 负责：
 * 1. 维护当前可用的全局凭据（30 分钟缓存，自动挑选一个已登录用户的凭据并校验）；
 * 2. 按用户读取、登录/刷新/手动设置后持久化，并主动失效缓存；
 * 3. 与数据库 JSON 字段（sys_user.bili_cookies）互转，兼容旧数据格式。
 */
@Slf4j
@Component
public class BilibiliCredentialManager {

    private static final long CACHE_TTL_MILLIS = 30 * 60 * 1000L;

    private final IUserService userService;
    private final BilibiliApiClient apiClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExpiringCache<Credential> cache;

    public BilibiliCredentialManager(IUserService userService, BilibiliApiClient apiClient) {
        this.userService = userService;
        this.apiClient = apiClient;
        this.cache = new ExpiringCache<>(CACHE_TTL_MILLIS, this::loadCurrentFromDb);
    }

    /**
     * 当前可用的 B 站凭据（来自任一已登录用户）；没有可用凭据时抛出异常。
     */
    public Credential current() {
        return cache.get();
    }

    /**
     * 当前可用凭据；没有时返回匿名凭据（未登录状态），用于可匿名访问的接口。
     */
    public Credential currentOrAnonymous() {
        try {
            return current();
        } catch (RuntimeException e) {
            return new Credential();
        }
    }

    /**
     * 读取指定用户的 B 站凭据；未设置时返回空凭据。
     */
    public Credential ofUser(Long userId) {
        SysUser user = userService.getById(userId);
        return parse(user == null ? null : user.getBiliCookies());
    }

    public Credential ofUser(SysUser user) {
        return parse(user == null ? null : user.getBiliCookies());
    }

    /**
     * 保存指定用户的 B 站凭据并失效全局缓存。
     */
    public void save(Long userId, Credential credential) {
        SysUser update = new SysUser();
        update.setId(userId);
        update.setBiliCookies(toJson(credential));
        userService.updateById(update);
        cache.invalidate();
    }

    public void save(SysUser user, Credential credential) {
        user.setBiliCookies(toJson(credential));
        userService.updateById(user);
        cache.invalidate();
    }

    /**
     * 凭据是否有效（调用个人信息接口校验）。
     */
    public boolean isValid(Credential credential) {
        if (credential == null || StrUtil.isBlank(credential.getSessdata())) {
            return false;
        }
        try {
            apiClient.user().getSelfInfo(credential);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 解析数据库中的 bili_cookies JSON。
     */
    public Credential parse(String json) {
        Credential credential = new Credential();
        if (StrUtil.isBlank(json)) {
            return credential;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node == null || !node.isObject()) {
                return credential;
            }
            credential.setSessdata(Credential.normalizeSessdata(text(node, "sessdata", "SESSDATA")));
            credential.setBili_jct(text(node, "bili_jct"));
            credential.setBuvid3(text(node, "buvid3"));
            credential.setBuvid4(text(node, "buvid4"));
            credential.setDedeuserid(text(node, "dedeuserid", "DedeUserID"));
            credential.setAc_time_value(text(node, "ac_time_value"));
            credential.setProxy(text(node, "proxy"));
        } catch (Exception e) {
            log.error("解析b站cookie失败: ", e);
        }
        return credential;
    }

    /**
     * 序列化为数据库保存格式（与旧格式保持一致）。
     */
    public String toJson(Credential credential) {
        ObjectNode node = objectMapper.createObjectNode();
        if (credential == null) {
            return node.toString();
        }
        putIfNotBlank(node, "sessdata", credential.getSessdata());
        putIfNotBlank(node, "bili_jct", credential.getBili_jct());
        putIfNotBlank(node, "buvid3", credential.getBuvid3());
        putIfNotBlank(node, "buvid4", credential.getBuvid4());
        putIfNotBlank(node, "dedeuserid", credential.getDedeuserid());
        putIfNotBlank(node, "ac_time_value", credential.getAc_time_value());
        putIfNotBlank(node, "proxy", credential.getProxy());
        return node.toString();
    }

    private Credential loadCurrentFromDb() {
        log.debug("从数据库加载b站可用凭据");
        List<SysUser> users = userService.list();
        List<SysUser> candidates = users.stream()
                .filter(user -> StrUtil.isNotBlank(user.getBiliCookies()))
                .toList();
        if (candidates.isEmpty()) {
            throw new RuntimeException("没有b站cookie");
        }
        for (SysUser user : candidates) {
            Credential credential = parse(user.getBiliCookies());
            if (!isValid(credential)) {
                continue;
            }
            return credential;
        }
        throw new RuntimeException("没有可用b站cookie");
    }

    private static String text(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.get(key);
            if (value != null && !value.isNull() && StrUtil.isNotBlank(value.asText())) {
                return value.asText();
            }
        }
        return null;
    }

    private static void putIfNotBlank(ObjectNode node, String key, String value) {
        if (StrUtil.isNotBlank(value)) {
            node.put(key, value);
        }
    }
}
