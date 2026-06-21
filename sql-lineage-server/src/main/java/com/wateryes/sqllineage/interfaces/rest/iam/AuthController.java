package com.wateryes.sqllineage.interfaces.rest.iam;

import com.wateryes.sqllineage.application.iam.AuthUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.LoginRequestDTO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.LoginResponseDTO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.MenuRouterDTO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.UserInfoDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 认证控制器
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthUseCase authUseCase;

    public AuthController(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    public Result<LoginResponseDTO> login(@RequestBody LoginRequestDTO request) {
        LoginResponseDTO response = authUseCase.login(request.getUsername(), request.getPassword());
        return Result.success(response);
    }

    /**
     * 获取当前用户信息
     */
    @GetMapping("/getInfo")
    public Result<UserInfoDTO> getInfo() {
        return Result.success(authUseCase.getInfo());
    }

    /**
     * 获取当前用户路由菜单
     */
    @GetMapping("/getRouters")
    public Result<List<MenuRouterDTO>> getRouters() {
        return Result.success(authUseCase.getRouters());
    }
}
