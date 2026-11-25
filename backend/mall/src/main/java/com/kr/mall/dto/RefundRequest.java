package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 用户申请退款。 */
public record RefundRequest(
        @NotBlank(message = "请填写退款原因")
        @Size(max = 500, message = "退款原因不能超过 500 个字符")
        String reason
) {
}
