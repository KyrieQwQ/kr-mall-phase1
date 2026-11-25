package com.kr.mall.common;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * 分页返回结构。
 * <p>
 * 直接返回 Spring Data 的 {@code Page} 有两个问题：
 * <ol>
 *     <li>JSON 字段过多（pageable、sort、first、last 等），前后端契约不稳定；</li>
 *     <li>换掉持久化实现时，接口会被 Spring Data 的类绑定。</li>
 * </ol>
 * 因此统一收敛成 content / page / size / totalElements / totalPages 五个字段。
 *
 * @param content       当前页数据
 * @param page          当前页码（从 0 开始）
 * @param size          每页条数
 * @param totalElements 总记录数
 * @param totalPages    总页数
 */
public record PageResult<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    /** 原样包装一页数据 */
    public static <T> PageResult<T> of(Page<T> page) {
        return new PageResult<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    /** 包装一页数据，并在同一页内做实体 -> DTO 转换 */
    public static <S, T> PageResult<T> of(Page<S> page, Function<S, T> mapper) {
        return new PageResult<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** 包装一页已经转换好的数据（批量装配场景，避免逐条 map） */
    public static <S, T> PageResult<T> of(Page<S> page, List<T> content) {
        return new PageResult<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
