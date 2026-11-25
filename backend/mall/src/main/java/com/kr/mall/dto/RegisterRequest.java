package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 注册请求。
 * <p>
 * 用 DTO 而不是直接接收 User 实体，原因：
 * <ul>
 *     <li>实体字段（role / status / shopId）不允许客户端写入，DTO 天然只暴露该暴露的字段；</li>
 *     <li>校验规则写在 DTO 上，Controller 只需要一个 @Valid。</li>
 * </ul>
 */
public record RegisterRequest(

        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 50, message = "用户名长度需为 3~50 个字符")
        @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "用户名只能包含字母、数字和下划线")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 72, message = "密码长度需为 6~72 个字符")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                message = "密码至少 8 位，且需同时包含字母和数字")
        String password,

        /** 只允许 USER / MERCHANT；缺省按 USER 处理 */
        @Pattern(regexp = "USER|MERCHANT", message = "角色只能是 USER 或 MERCHANT")
        String role
) {
}
