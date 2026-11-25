package com.kr.mall.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * 分页参数统一入口。
 * <p>
 * 前端传什么都不能让服务端失控：
 * <ul>
 *     <li>页码为负 -> 归零；</li>
 *     <li>每页条数缺失/非法 -> 默认 20；超过 100 -> 截断到 100（防止一次拉全表）。</li>
 * </ul>
 */
public final class Paging {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    /** 列表默认排序：创建时间倒序，同一时刻再用 id 倒序保证稳定 */
    public static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    /** 商品/分类等没有 createdAt 的表使用的主键排序 */
    public static final Sort ID_DESC = Sort.by(Sort.Direction.DESC, "id");

    private Paging() {
    }

    public static Pageable of(int page, int size) {
        return of(page, size, NEWEST_FIRST);
    }

    public static Pageable of(int page, int size, Sort sort) {
        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        return PageRequest.of(safePage, safeSize, sort);
    }
}
