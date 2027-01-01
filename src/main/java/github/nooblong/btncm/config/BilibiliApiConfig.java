package github.nooblong.btncm.config;

import github.nooblong.btncm.bilibiliapi.BilibiliApiClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 将 bilibiliapi 的入口类注册为 Spring Bean，保持 bilibiliapi 包本身不依赖 Spring
 */
@Configuration
public class BilibiliApiConfig {

    @Bean
    public BilibiliApiClient bilibiliApiClient() {
        return new BilibiliApiClient();
    }
}
