package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 买家填写退货物流单号。 */
public record ReturnShipRequest(
        @NotBlank(message = "请填写退货物流单号")
        @Size(max = 64, message = "物流单号不能超过 64 个字符")
        String trackingNo
) {
}
