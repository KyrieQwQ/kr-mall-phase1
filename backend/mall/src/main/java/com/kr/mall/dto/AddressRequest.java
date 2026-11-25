package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 新增收货地址请求。 */
public record AddressRequest(
        @NotBlank(message = "收货人不能为空")
        @Size(max = 50, message = "收货人不能超过 50 个字符")
        String receiver,

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "详细地址不能为空")
        @Size(max = 500, message = "详细地址不能超过 500 个字符")
        String detail,

        Boolean isDefault
) {
}
