package github.nooblong.btncm.netmusicapi;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AesEncryptEnum {

    CBC("CBC"),
    ECB("ECB");

    private final String type;

}
