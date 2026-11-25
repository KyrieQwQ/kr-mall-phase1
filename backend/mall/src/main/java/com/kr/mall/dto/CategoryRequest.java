package com.kr.mall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 分类新增/修改请求。
 * <p>
 * parentId 为空表示一级分类（频道）；有值表示二级分类，只能挂在一级分类下。
 * slug 是 URL 用的稳定标识，只允许小写字母、数字和短横线。
 */
public record CategoryRequest(
        @NotBlank(message = "分类名称不能为空")
        @Size(max = 50, message = "分类名称不能超过 50 个字符")
        String name,

        @Pattern(regexp = "^[a-z0-9-]{1,64}$", message = "slug 只能是小写字母、数字和短横线，1-64 位")
        String slug,

        @Size(max = 50, message = "分类图标不能超过 50 个字符")
        String icon,

        @Size(max = 500, message = "分类图不能超过 500 个字符")
        String image,

        Long parentId,

        @Min(value = 0, message = "排序值不能为负")
        Integer sort
) {
}
