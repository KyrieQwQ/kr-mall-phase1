package com.kr.mall.controller;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.Result;
import com.kr.mall.dto.LoginRequest;
import com.kr.mall.dto.LoginResponse;
import com.kr.mall.dto.ProfileResponse;
import com.kr.mall.dto.RegisterRequest;
import com.kr.mall.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册 / 登录。
 * <p>
 * Controller 只做三件事：接参数、调服务、包 Result。业务规则全部在 {@link AuthService}。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 用户注册：角色只能是 USER / MERCHANT，商家会自动创建店铺 */
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Result.success();
    }

    /** 用户登录：成功返回 JWT 与基础身份信息；同一账号连续失败会被限流 */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                       HttpServletRequest httpRequest) {
        return Result.success(authService.login(request, httpRequest.getRemoteAddr()));
    }

    /** 当前登录用户资料：商家后台用来刷新店铺审核状态 */
    @GetMapping("/me")
    public Result<ProfileResponse> me(HttpServletRequest request) {
        return Result.success(authService.me(AuthContext.userId(request)));
    }

    /** 用户登出：令牌版本自增，已签发的旧 Token 立即失效 */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(AuthContext.userId(request));
        return Result.success();
    }
}
