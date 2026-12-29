package github.nooblong.btncm.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 应用运行目录等可配置属性。
 */
@Slf4j
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "btncm")
public class AppProperties {

    /**
     * 临时文件目录，默认 ${java.io.tmpdir}/btncm，可通过 btncm.tmp-folder 覆盖。
     */
    private Path tmpFolder;

    @PostConstruct
    public void init() {
        if (tmpFolder == null) {
            tmpFolder = Paths.get(System.getProperty("java.io.tmpdir"), "btncm");
        }
        try {
            Files.createDirectories(tmpFolder);
            tmpFolder = tmpFolder.toAbsolutePath();
            log.info("临时文件夹准备完成：{}", tmpFolder);
        } catch (IOException e) {
            throw new UncheckedIOException("无法创建临时文件夹: " + tmpFolder, e);
        }
    }
}
