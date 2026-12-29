package github.nooblong.btncm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/**
 * 对外暴露的用户信息，不包含密码与 Cookie。
 */
@Data
public class UserVo {

    private Long id;
    private String username;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date expire;
}
