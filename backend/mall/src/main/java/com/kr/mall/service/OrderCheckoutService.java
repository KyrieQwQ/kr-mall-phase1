package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.dto.CheckoutRequest;
import com.kr.mall.dto.CheckoutResult;
import com.kr.mall.entity.Address;
import com.kr.mall.entity.CartItem;
import com.kr.mall.entity.Coupon;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderItem;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.UserCoupon;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.CouponRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.UserCouponRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 下单结算服务（从 OrderController 下沉）。
 * <p>
 * 金额与库存规则（本类唯一权威实现，前端传入的金额一律忽略）：
 * <ul>
 *     <li>金额 = SKU 当前价 × 数量，由后端重算；明细价格与规格文本写入 OrderItem 快照；</li>
 *     <li>优惠券抵扣上限 = 本单金额，实付不会为负；</li>
 *     <li>多店拆单时优惠按原价占比分摊，最后一店吃掉取整尾差；</li>
 *     <li>库存分两段扣：先按 SKU 原子扣减（防超卖的唯一依据），再同步商品聚合库存；
 *         两段都按 ID 升序，锁顺序全局一致，避免与取消链路交叉死锁；</li>
 *     <li>优惠券用条件 UPDATE 核销，两个并发结算不可能同时用掉同一张券；</li>
 *     <li>同一 X-Request-Id 只处理一次，重复提交返回首次生成的整批订单。</li>
 * </ul>
 */
@Service
public class OrderCheckoutService {

    /** 历史数据中 shopId 为空的商品归到官方店铺 1 */
    private static final long PLATFORM_SHOP_ID = 1L;

    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final ProductSkuRepository skuRepository;
    private final OrderRepository orderRepository;
    private final AddressRepository addressRepository;
    private final UserCouponRepository userCouponRepository;
    private final CouponRepository couponRepository;
    private final CheckoutIdempotencyService idempotency;
    private final OrderViewAssembler orderViewAssembler;

    public OrderCheckoutService(CartItemRepository cartItemRepository,
                                ProductRepository productRepository,
                                ProductSkuRepository skuRepository,
                                OrderRepository orderRepository,
                                AddressRepository addressRepository,
                                UserCouponRepository userCouponRepository,
                                CouponRepository couponRepository,
                                CheckoutIdempotencyService idempotency,
                                OrderViewAssembler orderViewAssembler) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.orderRepository = orderRepository;
        this.addressRepository = addressRepository;
        this.userCouponRepository = userCouponRepository;
        this.couponRepository = couponRepository;
        this.idempotency = idempotency;
        this.orderViewAssembler = orderViewAssembler;
    }

    /**
     * 结算入口。
     * <p>
     * 整个方法处于同一事务中：任何一步失败都会回滚库存、优惠券和订单，
     * 不会出现「接口返回失败但库存已扣、券已核销」的半成品状态。
     */
    @Transactional
    public CheckoutResult checkout(Long userId, String requestId, CheckoutRequest request) {
        String id = normalizeRequestId(requestId);

        // 已完成过的同一请求：直接返回首次结果，不重复下单
        Optional<Long> finishedOrderId = idempotency.findCompletedOrderId(userId, id);
        if (finishedOrderId.isPresent()) {
            List<Order> batch = orderRepository
                    .findByUserIdAndCheckoutNoOrderByIdAsc(userId, id);
            if (!batch.isEmpty()) {
                return new CheckoutResult(orderViewAssembler.assemble(batch));
            }
            // 订单已不存在（被清理等），释放占位后允许重新下单
            idempotency.release(userId, id);
        }

        if (!idempotency.acquire(userId, id)) {
            throw new BusinessException(409, "该笔结算正在处理中，请勿重复提交");
        }

        try {
            return doCheckout(userId, id, request);
        } catch (RuntimeException ex) {
            // 失败即释放占位，否则用户在整个 TTL 内都无法重试
            idempotency.release(userId, id);
            throw ex;
        }
    }

    /**
     * 结算主体逻辑。
     * <p>
     * 方法内不要调用本类的其它 @Transactional 方法（自调用不会经过代理）；
     * 当前已经处于 {@link #checkout} 开启的事务中。
     */
    private CheckoutResult doCheckout(Long userId, String requestId, CheckoutRequest request) {
        // 地址必须属于当前用户：查不到即视为无权使用
        Address address = addressRepository.findByIdAndUserId(request.addressId(), userId)
                .orElseThrow(() -> new BusinessException(403, "收货地址不存在或无权访问"));

        // 加排他锁：同一购物车不能被两笔并发结算各下一单
        List<CartItem> cartItems = cartItemRepository.findByUserIdForUpdate(userId);
        if (cartItems.isEmpty()) {
            throw new BusinessException(400, "购物车为空");
        }

        // 批量加载 SKU 与商品：各一次查询，避免逐条 findById 的 N+1
        Map<Long, ProductSku> skuMap = skuRepository
                .findAllById(cartItems.stream().map(CartItem::getSkuId).distinct().toList()).stream()
                .collect(Collectors.toMap(ProductSku::getId, Function.identity()));
        List<Long> productIds = cartItems.stream().map(CartItem::getProductId).distinct().toList();
        Map<Long, Product> productMap = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        // 1. 校验，并把需要的字段复制成不可变快照：
        //    后面的原子 UPDATE 会 clear 持久化上下文，实体随之失效
        Map<Long, List<CheckoutLine>> linesByShop = new LinkedHashMap<>();
        Map<Long, BigDecimal> shopTotals = new LinkedHashMap<>();
        BigDecimal cartTotal = BigDecimal.ZERO;

        for (CartItem ci : cartItems) {
            int quantity = ci.getQuantity() == null ? 0 : ci.getQuantity();
            if (quantity < 1 || quantity > Constants.MAX_CART_QUANTITY) {
                throw new BusinessException(400, "购物车中存在非法数量，请先修正后再结算");
            }
            ProductSku sku = skuMap.get(ci.getSkuId());
            if (sku == null) {
                throw new BusinessException(400, "购物车中的商品已不存在，请重新选择");
            }
            Product product = productMap.get(sku.getProductId());
            if (product == null) {
                throw new BusinessException(400, "购物车中的商品已不存在，请重新选择");
            }
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new BusinessException(400, product.getName() + " 已下架");
            }
            if (!Boolean.TRUE.equals(sku.getActive())) {
                throw new BusinessException(400, product.getName() + " 的该规格已下架");
            }
            if (sku.getStock() == null || sku.getStock() < quantity) {
                throw new BusinessException(409, product.getName() + " 库存不足");
            }

            Long shopId = product.getShopId() != null ? product.getShopId() : PLATFORM_SHOP_ID;
            BigDecimal lineTotal = sku.getPrice().multiply(BigDecimal.valueOf(quantity));
            CheckoutLine line = new CheckoutLine(sku.getId(), product.getId(), quantity,
                    sku.getPrice(), sku.getSpecText(), product.getName(),
                    sku.getImageUrl() != null ? sku.getImageUrl() : product.getImageUrl(),
                    lineTotal);

            linesByShop.computeIfAbsent(shopId, key -> new ArrayList<>()).add(line);
            shopTotals.merge(shopId, lineTotal, BigDecimal::add);
            cartTotal = cartTotal.add(lineTotal);
        }

        // 2. 校验并核销优惠券
        BigDecimal totalDiscount = BigDecimal.ZERO;
        Long consumedUserCouponId = null;
        if (request.userCouponId() != null) {
            CouponApplication applied = consumeCoupon(userId, request.userCouponId(), cartTotal);
            consumedUserCouponId = applied.userCouponId();
            totalDiscount = applied.discount();
        }

        // 3. 扣库存：先 SKU（防超卖），再商品聚合库存（展示用）。
        //    两段都按 ID 升序，保证所有请求的加锁顺序一致，不会互相死锁。
        List<CheckoutLine> allLines = linesByShop.values().stream().flatMap(List::stream).toList();
        Map<Long, Integer> quantityBySku = new TreeMap<>();
        Map<Long, Integer> quantityByProduct = new TreeMap<>();
        for (CheckoutLine line : allLines) {
            quantityBySku.merge(line.skuId(), line.quantity(), Integer::sum);
            quantityByProduct.merge(line.productId(), line.quantity(), Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : quantityBySku.entrySet()) {
            // 原子扣减：并发下由数据库保证 stock 不会被扣成负数
            if (skuRepository.deductStock(entry.getKey(), entry.getValue()) == 0) {
                throw new BusinessException(409, "商品库存不足或已下架，请刷新后重试");
            }
        }
        for (Map.Entry<Long, Integer> entry : quantityByProduct.entrySet()) {
            productRepository.decreaseTotalStock(entry.getKey(), entry.getValue());
        }

        // 4. 按店铺生成订单，优惠按原价占比分摊（最后一店吃掉取整尾差）
        List<Map.Entry<Long, List<CheckoutLine>>> shops = new ArrayList<>(linesByShop.entrySet());
        List<Order> createdOrders = new ArrayList<>(shops.size());
        BigDecimal allocated = BigDecimal.ZERO;

        for (int shopIndex = 0; shopIndex < shops.size(); shopIndex++) {
            Long shopId = shops.get(shopIndex).getKey();
            List<CheckoutLine> shopLines = shops.get(shopIndex).getValue();
            BigDecimal shopOriginalTotal = shopTotals.get(shopId);

            BigDecimal shopDiscount = allocateDiscount(totalDiscount, cartTotal, shopOriginalTotal,
                    shopIndex == shops.size() - 1, allocated);
            if (shopIndex < shops.size() - 1) {
                allocated = allocated.add(shopDiscount);
            }
            // 兜底：单店优惠不得超过该店原价
            shopDiscount = shopDiscount.min(shopOriginalTotal).max(BigDecimal.ZERO);

            Order order = new Order();
            order.setUserId(userId);
            order.setShopId(shopId);
            order.setReceiverName(address.getReceiver());
            order.setReceiverPhone(address.getPhone());
            order.setReceiverAddress(address.getDetail());
            order.setStatus(OrderStatus.PENDING);
            order.setDiscountAmount(shopDiscount);
            // 记录本批次用掉的券与批次号：取消时据此判断能否退券（整批取消才退）
            order.setUserCouponId(consumedUserCouponId);
            order.setCheckoutNo(requestId);

            for (CheckoutLine line : shopLines) {
                // 库存已经在上面统一扣减；这里只写快照
                OrderItem item = new OrderItem();
                item.setOrder(order);
                item.setProductId(line.productId());
                item.setSkuId(line.skuId());
                item.setSkuSpecText(line.specText());
                item.setQuantity(line.quantity());
                item.setPrice(line.price());
                item.setProductName(line.productName());
                item.setProductImage(line.productImage());
                order.getItems().add(item);
            }

            // 订单实付 = 本店原价 - 本店分摊的优惠，兜底不为负
            order.setTotalAmount(shopOriginalTotal.subtract(shopDiscount).max(BigDecimal.ZERO));
            createdOrders.add(orderRepository.save(order));
        }

        // 只删本次读到的条目：期间新加购的商品要留在购物车里
        cartItemRepository.deleteByIds(cartItems.stream().map(CartItem::getId).toList());

        // 事务提交后再落幂等结果，避免「标记成功但事务回滚」
        if (!createdOrders.isEmpty()) {
            idempotency.completeAfterCommit(userId, requestId, createdOrders.get(0).getId());
        }

        return new CheckoutResult(orderViewAssembler.assemble(createdOrders));
    }

    /** 一条待下单明细的不可变快照，扣库存之后仍然可用 */
    private record CheckoutLine(
            Long skuId,
            Long productId,
            int quantity,
            BigDecimal price,
            String specText,
            String productName,
            String productImage,
            BigDecimal lineTotal) {
    }

    /**
     * 校验并核销优惠券。
     * <p>
     * 核销使用条件 UPDATE（status = USED where status = UNUSED），
     * 两个并发请求只有一个能返回 1，另一个拿到 409，不可能重复抵扣。
     */
    private CouponApplication consumeCoupon(Long userId, Long userCouponId, BigDecimal cartTotal) {
        UserCoupon userCoupon = userCouponRepository.findById(userCouponId)
                .filter(uc -> userId.equals(uc.getUserId()))
                .orElseThrow(() -> new BusinessException(403, "优惠券不存在或不属于当前用户"));

        if (!Constants.COUPON_STATUS_UNUSED.equals(userCoupon.getStatus())) {
            throw new BusinessException(409, "优惠券已使用或不可用，请重新选择");
        }
        if (userCoupon.getExpireTime() != null
                && !userCoupon.getExpireTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException(400, "优惠券已过期，请重新选择");
        }

        Coupon coupon = couponRepository.findById(userCoupon.getCouponId())
                .orElseThrow(() -> new BusinessException(400, "优惠券模板不存在"));
        BigDecimal minAmount = coupon.getMinAmount() == null
                ? BigDecimal.ZERO : coupon.getMinAmount();
        if (cartTotal.compareTo(minAmount) < 0) {
            throw new BusinessException(400, "未达到优惠券使用门槛");
        }

        int rows = userCouponRepository.markUsed(userCouponId, userId);
        if (rows == 0) {
            throw new BusinessException(409, "优惠券已被使用，请刷新后重试");
        }

        // 抵扣不得超过订单金额，避免出现负数应收
        BigDecimal discount = coupon.getDiscountAmount() == null
                ? BigDecimal.ZERO : coupon.getDiscountAmount().min(cartTotal);
        return new CouponApplication(userCouponId, discount);
    }

    /** 本次结算实际使用到的优惠券及抵扣金额 */
    private record CouponApplication(Long userCouponId, BigDecimal discount) {
    }

    /**
     * 优惠分摊。
     * <p>
     * 非最后一店按比例四舍五入，最后一店取「总优惠 - 已分摊」，
     * 保证各店分摊之和严格等于总优惠，不会出现 0.01 的尾差。
     */
    private BigDecimal allocateDiscount(BigDecimal totalDiscount,
                                        BigDecimal cartTotal,
                                        BigDecimal shopTotal,
                                        boolean lastShop,
                                        BigDecimal allocated) {
        if (totalDiscount.signum() <= 0 || cartTotal.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        if (lastShop) {
            return totalDiscount.subtract(allocated).max(BigDecimal.ZERO);
        }
        return totalDiscount.multiply(shopTotal)
                .divide(cartTotal, 2, RoundingMode.HALF_UP);
    }

    /** 幂等标识：优先请求头，兼容请求体；长度限制防止超长 key */
    private String normalizeRequestId(String requestId) {
        String id = requestId == null ? null : requestId.trim();
        if (id == null || id.isEmpty() || id.length() > 64) {
            throw new BusinessException(400, "缺少或非法的幂等标识 X-Request-Id（1~64 字符）");
        }
        return id;
    }
}
