package com.kr.mall.dto;

import jakarta.validation.constraints.Size;

/** 退款审核备注（可空）。 */
public record RefundDecisionRequest(
        @Size(max = 500, message = "处理备注不能超过 500 个字符")
        String note
) {
}
