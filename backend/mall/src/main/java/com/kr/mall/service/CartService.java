package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.dto.CartItemRequest;
import com.kr.mall.dto.CartItemView;
import com.kr.mall.dto.ProductSnapshot;
import com.kr.mall.entity.CartItem;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ShopRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 购物车服务。
 * <p>
 * 关键改动：
 * <ul>
 *     <li>列表接口一次批量加载商品，返回带商品快照的 DTO，前端不再对每条明细发一次请求；</li>
 *     <li>数量累加用原子 UPDATE，避免并发加购时后写覆盖先写；</li>
 *     <li>所有「按 id 改/删」都带 userId 条件，杜绝水平越权。</li>
 * </ul>
 */
@Service
public class CartService {

    private static final String PLATFORM_SHOP_NAME = "平台自营";
    private static final String UNKNOWN_SHOP_NAME = "未知店铺";

    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;

    public CartService(CartItemRepository cartItemRepository,
                       ProductRepository productRepository,
                       ShopRepository shopRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
    }

    /** 购物车列表：1 次条目查询 + 1 次商品批量查询，彻底消除 N+1 */
    @Transactional(readOnly = true)
    public List<CartItemView> list(Long userId) {
        List<CartItem> items = cartItemRepository.findByUserIdOrderByIdAsc(userId);
        if (items.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = items.stream().map(CartItem::getProductId).distinct().toList();
        Map<Long, Product> productMap = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, String> shopNames = shopNamesOf(productMap.values());

        return items.stream().map(item -> {
            Product p = productMap.get(item.getProductId());
            ProductSnapshot snapshot = p == null
                    ? new ProductSnapshot(item.getProductId(), "商品已下架", BigDecimal.ZERO,
                            0, null, false, null, false, null)
                    : snapshotOf(p, shopNames);
            return new CartItemView(item.getId(), item.getProductId(),
                    item.getQuantity() == null ? 0 : item.getQuantity(), snapshot);
        }).toList();
    }

    /** 加入购物车：已存在则累加 */
    @Transactional
    public void add(Long userId, CartItemRequest request) {
        int quantity = request.quantity() == null ? 1 : request.quantity();
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new BusinessException(400, "商品不存在"));
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new BusinessException(400, "商品已下架");
        }

        CartItem existing = cartItemRepository
                .findByUserIdAndProductId(userId, request.productId())
                .orElse(null);

        int already = existing == null || existing.getQuantity() == null ? 0 : existing.getQuantity();
        if (already + quantity > Constants.MAX_CART_QUANTITY) {
            throw new BusinessException(400, "单个商品购买数量不能超过 " + Constants.MAX_CART_QUANTITY);
        }
        // 注意：购物车允许数量暂时超过库存（库存可能被他人同时买走），
        // 真正的库存校验在结算时由原子 UPDATE 完成，避免超卖。

        if (existing != null) {
            // 原子累加：并发加购不会互相覆盖
            int rows = cartItemRepository.incrementQuantity(existing.getId(), quantity, Constants.MAX_CART_QUANTITY);
            if (rows == 0) {
                throw new BusinessException(400, "单个商品购买数量不能超过 " + Constants.MAX_CART_QUANTITY);
            }
            return;
        }

        CartItem item = new CartItem();
        item.setUserId(userId);
        item.setProductId(request.productId());
        item.setQuantity(quantity);
        try {
            // 依赖 (user_id, product_id) 唯一索引兜底并发插入
            cartItemRepository.saveAndFlush(item);
        } catch (DataIntegrityViolationException ex) {
            // 事务会被回滚，提示客户端重试即可；不要在这里继续累加（Session 已不可用）
            throw new BusinessException(409, "该商品已在购物车中，请刷新后重试");
        }
    }

    /** 修改数量：只能改自己的条目 */
    @Transactional
    public void updateQuantity(Long userId, Long itemId, int quantity) {
        CartItem item = cartItemRepository.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> new BusinessException(403, "购物车条目不存在或无权访问"));
        // 数量上限由 DTO 校验；库存是否足够留给结算时的原子扣减判断
        // 托管实体由脏检查落库，不额外 save
        item.setQuantity(quantity);
    }

    /** 删除条目：同样限定归属 */
    @Transactional
    public void remove(Long userId, Long itemId) {
        CartItem item = cartItemRepository.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> new BusinessException(403, "购物车条目不存在或无权访问"));
        cartItemRepository.delete(item);
    }

    private ProductSnapshot snapshotOf(Product p, Map<Long, String> shopNames) {
        boolean available = Boolean.TRUE.equals(p.getActive())
                && p.getStock() != null && p.getStock() > 0;
        String shopName = p.getShopId() == null
                ? PLATFORM_SHOP_NAME
                : shopNames.getOrDefault(p.getShopId(), UNKNOWN_SHOP_NAME);
        return new ProductSnapshot(p.getId(), p.getName(), p.getPrice(), p.getStock(),
                p.getImageUrl(), p.getActive(), p.getShopId(), available, shopName);
    }

    /** 批量查店铺名：一次查询覆盖整页购物车，避免逐条查店铺造成 N+1 */
    private Map<Long, String> shopNamesOf(Collection<Product> products) {
        List<Long> shopIds = products.stream()
                .map(Product::getShopId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (shopIds.isEmpty()) {
            return Map.of();
        }
        return shopRepository.findAllById(shopIds).stream()
                .collect(Collectors.toMap(Shop::getId,
                        shop -> shop.getName() == null ? UNKNOWN_SHOP_NAME : shop.getName()));
    }
}
