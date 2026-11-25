package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 店铺信息修改请求。
 * <p>
 * 只允许改展示信息：状态（营业/关停）由平台管理员控制，开店时间只读。
 */
public record ShopUpdateRequest(
        @NotBlank(message = "店铺名称不能为空")
        @Size(max = 100, message = "店铺名称不能超过 100 个字符")
        String name,

        @Size(max = 500, message = "店铺 Logo 地址不能超过 500 个字符")
        String logo,

        @Size(max = 500, message = "店铺公告不能超过 500 个字符")
        String description
) {
}
