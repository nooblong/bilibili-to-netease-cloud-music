package github.nooblong.btncm.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import github.nooblong.btncm.dto.AuthRequest;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.exception.BusinessException;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.JwtUtil;
import github.nooblong.btncm.utils.PasswordUtil;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户接口
 */
@RestController
@Slf4j
public class UserController {

    private final IUserService userService;

    public UserController(IUserService userService) {
        this.userService = userService;
    }

    @PostMapping("/login")
    public Result<String> login(@Valid @RequestBody AuthRequest request) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, request.getUsername());
        List<SysUser> userList = userService.list(wrapper);
        if (userList.isEmpty()) {
            return Result.fail("登录失败");
        }
        SysUser user = userList.get(0);
        if (!PasswordUtil.matches(request.getPassword(), user.getPassword())) {
            return Result.fail("登录失败");
        }
        // 存量明文密码在登录成功后自动升级为 BCrypt
        if (!PasswordUtil.isBcryptHash(user.getPassword())) {
            SysUser update = new SysUser();
            update.setId(user.getId());
            update.setPassword(PasswordUtil.encode(request.getPassword()));
            userService.updateById(update);
        }
        String token;
        try {
            token = JwtUtil.generateToken(user);
        } catch (Exception e) {
            return Result.fail("token生成失败");
        }
        return Result.ok("登录成功", token);
    }

    @PostMapping("/register")
    public Result<String> register(@Valid @RequestBody AuthRequest request) {
        Long count = userService.lambdaQuery().eq(SysUser::getUsername, request.getUsername()).count();
        if (count > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "注册失败，可能存在相同用户名");
        }
        SysUser sysUser = new SysUser();
        sysUser.setUsername(request.getUsername());
        sysUser.setPassword(PasswordUtil.encode(request.getPassword()));
        sysUser.setIsAdmin(0);
        try {
            userService.save(sysUser);
            return Result.ok("注册成功");
        } catch (Exception e) {
            log.warn("注册失败: {}", e.getMessage());
            throw new BusinessException(HttpStatus.CONFLICT, "注册失败，可能存在相同用户名");
        }
    }

    @PostMapping("/refreshToken")
    public Result<String> refreshToken(HttpServletResponse response) {
        try {
            SysUser user = JwtUtil.verifierFromContext();
            String result = JwtUtil.generateToken(user);
            response.setHeader("Access-Token", result);
        } catch (Exception e) {
            return Result.fail("刷新失败");
        }
        return Result.ok("刷新成功");
    }

    @GetMapping("/isAuthToken")
    public Result<String> isAuthToken(HttpServletResponse response) {
        try {
            JwtUtil.verifierFromContext();
        } catch (Exception e) {
            return Result.fail("未登录");
        }
        return Result.ok("已登录");
    }

}
