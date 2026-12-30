package github.nooblong.btncm.service;

import com.baomidou.mybatisplus.extension.service.IService;
import github.nooblong.btncm.entity.SysUser;
import okhttp3.Cookie;

import java.util.List;
import java.util.Map;

public interface IUserService extends IService<SysUser> {
    /**
     * 获取cookie
     */
    Map<String, String> getNeteaseCookieMap(Long id);

    /**
     * 获取cookie
     */
    List<Cookie> getNeteaseOkhttpCookie(Long id);

    /**
     * 更新cookie
     */
    void updateNeteaseCookieByOkhttpCookie(Long id, List<Cookie> cookieList);

    /**
     * 获取网易云 Cookie 过期时间（毫秒时间戳），未知时返回 null
     */
    Long getNeteaseCookieExpireAt(Long id);

    /**
     * 更新cookie
     */
    void updateNeteaseCookieByCookieMap(Long id, Map<String, String> cookieMap);

    /**
     * 更新cookie并记录过期时间（expireAt 为空时清除旧过期时间）
     */
    void updateNeteaseCookieByCookieMap(Long id, Map<String, String> cookieMap, Long expireAt);

    /**
     * 统计信息
     */
    Integer visitTimes();

    /**
     * 统计信息
     */
    Integer visitToday();

    /**
     * 统计信息
     */
    Integer visitTodayTimes();
}
