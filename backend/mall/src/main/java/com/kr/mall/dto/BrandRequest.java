package com.kr.mall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 品牌新增/修改请求。status 只接受 ACTIVE / INACTIVE，由服务端校验。 */
public record BrandRequest(
        @NotBlank(message = "品牌名不能为空")
        @Size(max = 50, message = "品牌名不能超过 50 个字符")
        String name,

        @Size(max = 500, message = "logo 地址不能超过 500 个字符")
        String logo,

        @Size(max = 500, message = "品牌简介不能超过 500 个字符")
        String description,

        @Min(value = 0, message = "排序值不能为负")
        Integer sort,

        String status
) {
}
