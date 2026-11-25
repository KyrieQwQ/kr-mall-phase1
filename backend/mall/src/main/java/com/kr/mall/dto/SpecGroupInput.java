package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 规格组入参：一个商品的一个规格维度，例如「颜色」及其可选值。
 * <p>
 * 只传规格值文本，规格组与规格值的 ID 由服务端按「商品 + 名称」解析，
 * 这样后台表单提交的是一份可读数据，不需要先建规格再选 ID。
 */
public record SpecGroupInput(
        @NotBlank(message = "规格名不能为空")
        @Size(max = 30, message = "规格名不能超过 30 个字符")
        String name,

        @NotEmpty(message = "规格值不能为空")
        List<@NotBlank(message = "规格值不能为空")
             @Size(max = 50, message = "规格值不能超过 50 个字符") String> values
) {
}
