package github.nooblong.btncm.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.mapper.UserMapper;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.CommonUtil;
import jakarta.annotation.Nonnull;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Cookie;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, SysUser> implements IUserService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Nonnull
    @Override
    public Map<String, String> getNeteaseCookieMap(Long id) {
        SysUser byId = getById(id);
        if (byId == null) {
            return new LinkedHashMap<>();
        }
        Map<String, String> cookieMap = new LinkedHashMap<>(CommonUtil.convertJsonToMap(byId.getNetCookies()));
        // 过滤掉内部保留字段，避免被当成真实 Cookie 发送给网易云
        cookieMap.remove(CommonUtil.NETEASE_COOKIE_EXPIRE_KEY);
        return cookieMap;
    }

    @Override
    public Long getNeteaseCookieExpireAt(Long id) {
        SysUser byId = getById(id);
        if (byId == null || StrUtil.isBlank(byId.getNetCookies())) {
            return null;
        }
        try {
            JsonNode node = OBJECT_MAPPER.readTree(byId.getNetCookies());
            JsonNode value = node == null ? null : node.get(CommonUtil.NETEASE_COOKIE_EXPIRE_KEY);
            if (value == null || value.isNull()) {
                return null;
            }
            if (value.isNumber()) {
                return value.asLong();
            }
            String text = value.asText();
            return StrUtil.isBlank(text) ? null : Long.parseLong(text);
        } catch (Exception e) {
            log.warn("解析网易cookie过期时间失败, 用户id: {}", id);
            return null;
        }
    }

    @Nonnull
    @Override
    public List<Cookie> getNeteaseOkhttpCookie(Long id) {
        Map<String, String> neteaseCookieMap = getNeteaseCookieMap(id);
        List<Cookie> cookies = new ArrayList<>();
        neteaseCookieMap.forEach((k, v) -> {
            cookies.add(new Cookie.Builder().name(k)
                    .value(v)
                    .domain("music.163.com")
                    .build());
        });
        return cookies;
    }

    @Override
    public void updateNeteaseCookieByOkhttpCookie(Long id, List<Cookie> cookieList) {
        SysUser byId = getById(id);
        if (cookieList == null || cookieList.isEmpty()) {
            return;
        }
        ObjectNode jsonNodes = CommonUtil.cookieListToObjectNode(cookieList);
        Long expireAt = CommonUtil.extractCookieExpireAt(cookieList);
        if (expireAt != null) {
            jsonNodes.put(CommonUtil.NETEASE_COOKIE_EXPIRE_KEY, expireAt);
        }
        byId.setNetCookies(jsonNodes.toString());
        updateById(byId);
    }

    @Override
    public void updateNeteaseCookieByCookieMap(Long id, Map<String, String> cookieMap) {
        updateNeteaseCookieByCookieMap(id, cookieMap, null);
    }

    @Override
    public void updateNeteaseCookieByCookieMap(Long id, Map<String, String> cookieMap, Long expireAt) {
        try {
            Map<String, String> safeCookieMap = cookieMap == null
                    ? Collections.emptyMap()
                    : new LinkedHashMap<>(cookieMap);
            safeCookieMap.remove(CommonUtil.NETEASE_COOKIE_EXPIRE_KEY);
            ObjectNode cookieNode = OBJECT_MAPPER.valueToTree(safeCookieMap);
            if (expireAt != null && expireAt > 0) {
                cookieNode.put(CommonUtil.NETEASE_COOKIE_EXPIRE_KEY, expireAt);
            }
            SysUser byId = getById(id);
            if (byId == null) {
                return;
            }
            byId.setNetCookies(cookieNode.toString());
            updateById(byId);
        } catch (Exception e) {
            log.error("更新网易cookie失败: ", e);
        }
    }

    @Override
    public Integer visitTimes() {
        return baseMapper.visitTimes();
    }

    @Override
    public Integer visitToday() {
        return baseMapper.visitToday();
    }

    @Override
    public Integer visitTodayTimes() {
        return baseMapper.visitTodayTimes();
    }
}
