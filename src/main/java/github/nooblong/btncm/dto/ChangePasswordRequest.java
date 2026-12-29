package github.nooblong.btncm.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChangePasswordRequest {

    @NotBlank(message = "密码不能为空")
    private String password;
}
