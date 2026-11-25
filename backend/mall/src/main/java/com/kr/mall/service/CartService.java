package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.dto.CartItemRequest;
import com.kr.mall.dto.CartItemView;
import com.kr.mall.entity.CartItem;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.Shop;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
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
 * 关键点：
 * <ul>
 *     <li>购物车的计量单位是 SKU：同一商品的不同规格是两行，同一规格才累加；</li>
 *     <li>列表接口一次批量加载 SKU 与商品，返回带快照的 DTO，前端不再逐条请求；</li>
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
    private final ProductSkuRepository skuRepository;
    private final ShopRepository shopRepository;

    public CartService(CartItemRepository cartItemRepository,
                       ProductRepository productRepository,
                       ProductSkuRepository skuRepository,
                       ShopRepository shopRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.shopRepository = shopRepository;
    }

    /** 购物车列表：条目、SKU、商品、店铺各一次批量查询，彻底消除 N+1 */
    @Transactional(readOnly = true)
    public List<CartItemView> list(Long userId) {
        List<CartItem> items = cartItemRepository.findByUserIdOrderByIdAsc(userId);
        if (items.isEmpty()) {
            return List.of();
        }
        Map<Long, ProductSku> skuMap = skuRepository
                .findAllById(items.stream().map(CartItem::getSkuId).distinct().toList()).stream()
                .collect(Collectors.toMap(ProductSku::getId, Function.identity()));
        Map<Long, Product> productMap = productRepository
                .findAllById(items.stream().map(CartItem::getProductId).distinct().toList()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, String> shopNames = shopNamesOf(productMap.values());

        return items.stream().map(item -> toView(item, skuMap.get(item.getSkuId()),
                productMap.get(item.getProductId()), shopNames)).toList();
    }

    /** 加入购物车：同一 SKU 已存在则累加 */
    @Transactional
    public void add(Long userId, CartItemRequest request) {
        int quantity = request.quantity() == null ? 1 : request.quantity();
        ProductSku sku = skuRepository.findById(request.skuId())
                .orElseThrow(() -> new BusinessException(400, "规格不存在"));
        if (!Boolean.TRUE.equals(sku.getActive())) {
            throw new BusinessException(400, "该规格已下架");
        }
        Product product = productRepository.findById(sku.getProductId())
                .orElseThrow(() -> new BusinessException(400, "商品不存在"));
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new BusinessException(400, "商品已下架");
        }

        CartItem existing = cartItemRepository.findByUserIdAndSkuId(userId, sku.getId()).orElse(null);
        int already = existing == null || existing.getQuantity() == null ? 0 : existing.getQuantity();
        if (already + quantity > Constants.MAX_CART_QUANTITY) {
            throw new BusinessException(400, "单个商品购买数量不能超过 " + Constants.MAX_CART_QUANTITY);
        }
        // 注意：购物车允许数量暂时超过库存（库存可能被他人同时买走），
        // 真正的库存校验在结算时由 SKU 上的原子 UPDATE 完成，避免超卖。

        if (existing != null) {
            int rows = cartItemRepository.incrementQuantity(existing.getId(), quantity,
                    Constants.MAX_CART_QUANTITY);
            if (rows == 0) {
                throw new BusinessException(400, "单个商品购买数量不能超过 " + Constants.MAX_CART_QUANTITY);
            }
            return;
        }

        CartItem item = new CartItem();
        item.setUserId(userId);
        item.setProductId(sku.getProductId());
        item.setSkuId(sku.getId());
        item.setSpecText(sku.getSpecText());
        item.setQuantity(quantity);
        try {
            // 依赖 (user_id, sku_id) 唯一索引兜底并发插入
            cartItemRepository.saveAndFlush(item);
        } catch (DataIntegrityViolationException ex) {
            // 事务会被回滚，提示客户端重试即可；不要在这里继续累加（Session 已不可用）
            throw new BusinessException(409, "该规格已在购物车中，请刷新后重试");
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

    /** 清空购物车：一条 DELETE，逐条加载再删是浪费 */
    @Transactional
    public void clear(Long userId) {
        cartItemRepository.deleteAllByUserId(userId);
    }

    private CartItemView toView(CartItem item, ProductSku sku, Product product,
                                Map<Long, String> shopNames) {
        int quantity = item.getQuantity() == null ? 0 : item.getQuantity();
        if (sku == null || product == null) {
            return new CartItemView(item.getId(), item.getSkuId(), item.getProductId(),
                    item.getSpecText(), quantity, BigDecimal.ZERO, 0,
                    "商品已下架", null, false, false, null, null);
        }
        boolean available = Boolean.TRUE.equals(sku.getActive())
                && Boolean.TRUE.equals(product.getActive())
                && sku.getStock() != null && sku.getStock() > 0;
        String shopName = product.getShopId() == null
                ? PLATFORM_SHOP_NAME
                : shopNames.getOrDefault(product.getShopId(), UNKNOWN_SHOP_NAME);
        return new CartItemView(item.getId(), sku.getId(), product.getId(),
                sku.getSpecText(), quantity, sku.getPrice(), sku.getStock(),
                product.getName(), sku.getImageUrl() != null ? sku.getImageUrl() : product.getImageUrl(),
                product.getActive(), available, product.getShopId(), shopName);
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
