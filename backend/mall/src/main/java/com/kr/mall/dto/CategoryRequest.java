package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 分类新增/修改请求。 */
public record CategoryRequest(
        @NotBlank(message = "分类名称不能为空")
        @Size(max = 50, message = "分类名称不能超过 50 个字符")
        String name,

        @Size(max = 50, message = "分类图标不能超过 50 个字符")
        String icon
) {
}
