package github.nooblong.btncm.config;

import github.nooblong.btncm.netmusic.NetMusicForwardInterceptor;
import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 让/direct的链接直接请求netmusic包的网易云接口，省去controller
 */
@Configuration
@AllArgsConstructor
public class MvcConfig implements WebMvcConfigurer {

    /**
     * 所有 @RestController 接口统一挂在 /api 前缀下，与前端请求路径保持一致
     */
    public static final String API_PREFIX = "/api";

    private final NetMusicForwardInterceptor netMusicForwardInterceptor;

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(API_PREFIX, HandlerTypePredicate.forAnnotation(RestController.class));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(netMusicForwardInterceptor)
                .addPathPatterns("/direct/**")
        ;
    }

}
