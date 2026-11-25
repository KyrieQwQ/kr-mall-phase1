package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.RefundView;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderItem;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.Refund;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.RefundRepository;
import com.kr.mall.repository.UserCouponRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 售后（退款 / 退货）服务。
 * <p>
 * 两种类型：
 * <ul>
 *     <li>REFUND：未发货的已支付订单，商家同意后立即退款，回补库存与券；</li>
 *     <li>RETURN：已发货 / 已完成订单，商家同意 → 买家填物流单号 → 商家确认收货后退款。</li>
 * </ul>
 * 拒绝时恢复申请前的订单状态（PAID / SHIPPED / COMPLETED）。
 */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    /** 视为「订单已终止」的状态：同批次全部取消或退款后才退回优惠券 */
    private static final Set<OrderStatus> TERMINAL_STATUSES =
            Set.of(OrderStatus.CANCELLED, OrderStatus.REFUNDED);

    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductSkuRepository skuRepository;
    private final UserCouponRepository userCouponRepository;
    private final NotificationService notificationService;

    public RefundService(RefundRepository refundRepository,
                         OrderRepository orderRepository,
                         ProductRepository productRepository,
                         ProductSkuRepository skuRepository,
                         UserCouponRepository userCouponRepository,
                         NotificationService notificationService) {
        this.refundRepository = refundRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.userCouponRepository = userCouponRepository;
        this.notificationService = notificationService;
    }

    /**
     * 申请售后：PAID 走仅退款，SHIPPED / COMPLETED 走退货退款。
     * 同一订单同时只能有一个待处理申请。
     */
    @Transactional
    public void apply(Long userId, Long orderId, String reason) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new BusinessException(403, "订单不存在或无权访问"));

        OrderStatus current = order.getStatus();
        String type;
        OrderStatus target;
        if (current == OrderStatus.PAID) {
            type = Constants.REFUND_TYPE_REFUND;
            target = OrderStatus.REFUNDING;
        } else if (order.getStatus() != null && OrderStatus.returnable().contains(current)) {
            type = Constants.REFUND_TYPE_RETURN;
            target = OrderStatus.RETURNING;
        } else {
            throw new BusinessException(409, "当前订单状态不能申请退款或退货");
        }

        OrderStatuses.requireTransition(current, target,
                Constants.REFUND_TYPE_REFUND.equals(type) ? "申请退款" : "申请退货");
        if (refundRepository.existsByOrderIdAndStatus(orderId, Constants.REFUND_STATUS_PENDING)) {
            throw new BusinessException(409, "该订单已有待处理的售后申请");
        }

        int rows = orderRepository.transitionForUser(orderId, userId, target, Set.of(current));
        OrderStatuses.ensureTransitioned(rows);

        Refund refund = new Refund();
        refund.setOrderId(orderId);
        refund.setUserId(userId);
        refund.setShopId(order.getShopId() == null ? 0L : order.getShopId());
        refund.setType(type);
        refund.setOriginStatus(current.name());
        refund.setReason(reason.trim());
        refundRepository.save(refund);

        notificationService.notifyMerchant(refund.getShopId(), "REFUND_REQUESTED",
                "新的售后申请",
                "订单 #" + orderId + " 申请" + (Constants.REFUND_TYPE_RETURN.equals(type) ? "退货" : "退款")
                        + "，请及时处理。",
                "/merchant/refunds");
    }

    // ---------------- 商家 ----------------

    @Transactional(readOnly = true)
    public PageResult<RefundView> merchantPage(Long shopId, String status, int page, int size) {
        Pageable pageable = Paging.of(page, size);
        Page<Refund> refunds = status == null || status.isBlank()
                ? refundRepository.findByShopId(shopId, pageable)
                : refundRepository.findByShopIdAndStatus(shopId, normalizeStatus(status), pageable);
        return pageOf(refunds);
    }

    @Transactional
    public void approveByMerchant(Long shopId, Long refundId, String note) {
        approve(requireForMerchant(shopId, refundId), true, shopId, note);
    }

    @Transactional
    public void rejectByMerchant(Long shopId, Long refundId, String note) {
        reject(requireForMerchant(shopId, refundId), true, shopId, note);
    }

    /** 商家确认收到退货，完成退款 */
    @Transactional
    public void receiveByMerchant(Long shopId, Long refundId, String note) {
        receive(requireForMerchant(shopId, refundId), true, shopId, note);
    }

    // ---------------- 平台管理员 ----------------

    @Transactional(readOnly = true)
    public PageResult<RefundView> adminPage(String status, int page, int size) {
        Pageable pageable = Paging.of(page, size);
        Page<Refund> refunds = status == null || status.isBlank()
                ? refundRepository.findAll(pageable)
                : refundRepository.findByStatus(normalizeStatus(status), pageable);
        return pageOf(refunds);
    }

    @Transactional
    public void approveByAdmin(Long refundId, String note) {
        approve(requireById(refundId), false, null, note);
    }

    @Transactional
    public void rejectByAdmin(Long refundId, String note) {
        reject(requireById(refundId), false, null, note);
    }

    @Transactional
    public void receiveByAdmin(Long refundId, String note) {
        receive(requireById(refundId), false, null, note);
    }

    // ---------------- 买家 ----------------

    /** 买家填写退货物流单号：订单 RETURNING → RETURN_SHIPPED */
    @Transactional
    public void markReturnShipped(Long userId, Long orderId, String trackingNo) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new BusinessException(403, "订单不存在或无权访问"));
        if (order.getStatus() != OrderStatus.RETURNING) {
            throw new BusinessException(409, "当前订单状态不能填写退货单号");
        }

        Refund refund = latestRefund(orderId)
                .orElseThrow(() -> new BusinessException(404, "售后申请不存在"));
        if (!Constants.REFUND_TYPE_RETURN.equals(refund.getType())
                || !Constants.REFUND_STATUS_APPROVED.equals(refund.getStatus())) {
            throw new BusinessException(409, "商家同意退货后才能填写物流单号");
        }

        int updated = refundRepository.markShipped(refund.getId(), trackingNo.trim());
        if (updated == 0) {
            throw new BusinessException(409, "售后申请状态已变化，请刷新后重试");
        }
        int rows = orderRepository.transitionForUser(
                orderId, userId, OrderStatus.RETURN_SHIPPED, Set.of(OrderStatus.RETURNING));
        OrderStatuses.ensureTransitioned(rows);

        notificationService.notifyMerchant(refund.getShopId(), "RETURN_SHIPPED",
                "买家已寄回商品",
                "订单 #" + orderId + " 已填写退货物流单号，请收到后确认。",
                "/merchant/refunds");
    }

    // ---------------- 内部 ----------------

    private Refund requireForMerchant(Long shopId, Long refundId) {
        return refundRepository.findByIdAndShopId(refundId, shopId)
                .orElseThrow(() -> new BusinessException(403, "售后申请不存在或无权处理"));
    }

    private Refund requireById(Long refundId) {
        return refundRepository.findById(refundId)
                .orElseThrow(() -> new BusinessException(404, "售后申请不存在"));
    }

    private java.util.Optional<Refund> latestRefund(Long orderId) {
        return refundRepository.findByOrderIdInOrderByIdDesc(List.of(orderId)).stream().findFirst();
    }

    /**
     * 同意售后：
     * 仅退款直接完成；退货只进入「等待买家寄回」，收到货后再完成退款。
     */
    private void approve(Refund refund, boolean merchant, Long shopId, String note) {
        Order order = orderRepository.findById(refund.getOrderId())
                .orElseThrow(() -> new BusinessException(404, "订单不存在"));

        if (Constants.REFUND_TYPE_RETURN.equals(refund.getType())) {
            if (order.getStatus() != OrderStatus.RETURNING) {
                throw new BusinessException(409, "订单当前状态不能同意退货");
            }
            int decided = refundRepository.decide(refund.getId(), Constants.REFUND_STATUS_APPROVED,
                    LocalDateTime.now(), normalizeNote(note));
            if (decided == 0) {
                throw new BusinessException(409, "售后申请已处理，请刷新后查看");
            }
            notificationService.notifyUser(order.getUserId(), "RETURN_APPROVED",
                    "退货申请已同意",
                    "订单 #" + order.getId() + " 已同意退货，请寄回商品并填写物流单号。",
                    "/orders");
            return;
        }

        OrderStatuses.requireTransition(order.getStatus(), OrderStatus.REFUNDED, "同意退款");

        // 条件 UPDATE 会清空持久化上下文，先把明细复制出来并按 productId 排序
        List<OrderItem> items = new ArrayList<>(order.getItems());
        items.sort(Comparator.comparing(OrderItem::getProductId));

        lockCoupon(order);

        int decided = refundRepository.decide(refund.getId(), Constants.REFUND_STATUS_REFUNDED,
                LocalDateTime.now(), normalizeNote(note));
        if (decided == 0) {
            throw new BusinessException(409, "售后申请已处理，请刷新后查看");
        }

        int rows = merchant
                ? orderRepository.transitionForShop(order.getId(), shopId,
                        OrderStatus.REFUNDED, Set.of(OrderStatus.REFUNDING))
                : orderRepository.transitionAny(order.getId(),
                        OrderStatus.REFUNDED, Set.of(OrderStatus.REFUNDING));
        OrderStatuses.ensureTransitioned(rows);

        restoreStock(order.getId(), items);
        returnCouponIfBatchTerminated(order);
        notificationService.notifyUser(order.getUserId(), "REFUND_COMPLETED",
                "退款已完成",
                "订单 #" + order.getId() + " 的退款已处理，库存与优惠券已退回。",
                "/orders");
    }
    /** 拒绝售后：恢复申请前的订单状态，不动库存与券 */
    private void reject(Refund refund, boolean merchant, Long shopId, String note) {
        Order order = orderRepository.findById(refund.getOrderId())
                .orElseThrow(() -> new BusinessException(404, "订单不存在"));

        int decided = refundRepository.decide(refund.getId(), Constants.REFUND_STATUS_REJECTED,
                LocalDateTime.now(), normalizeNote(note));
        if (decided == 0) {
            throw new BusinessException(409, "售后申请已处理，请刷新后查看");
        }

        if (Constants.REFUND_TYPE_RETURN.equals(refund.getType())) {
            OrderStatus origin = parseOrigin(refund);
            if (order.getStatus() != OrderStatus.RETURNING) {
                throw new BusinessException(409, "订单当前状态不能拒绝退货");
            }
            int rows = merchant
                    ? orderRepository.transitionForShop(order.getId(), shopId,
                            origin, Set.of(OrderStatus.RETURNING))
                    : orderRepository.transitionAny(order.getId(),
                            origin, Set.of(OrderStatus.RETURNING));
            OrderStatuses.ensureTransitioned(rows);
            notificationService.notifyUser(order.getUserId(), "RETURN_REJECTED",
                    "退货申请未通过",
                    "订单 #" + order.getId() + " 的退货申请未通过，可在订单页查看。",
                    "/orders");
            return;
        }

        OrderStatuses.requireTransition(order.getStatus(), OrderStatus.PAID, "拒绝退款");
        int rows = merchant
                ? orderRepository.transitionForShop(order.getId(), shopId,
                        OrderStatus.PAID, Set.of(OrderStatus.REFUNDING))
                : orderRepository.transitionAny(order.getId(),
                        OrderStatus.PAID, Set.of(OrderStatus.REFUNDING));
        OrderStatuses.ensureTransitioned(rows);
        notificationService.notifyUser(order.getUserId(), "REFUND_REJECTED",
                "退款申请未通过",
                "订单 #" + order.getId() + " 的退款申请未通过，可在订单页查看。",
                "/orders");
    }

    /** 确认收到退货：完成退款、回补库存与券 */
    private void receive(Refund refund, boolean merchant, Long shopId, String note) {
        if (!Constants.REFUND_TYPE_RETURN.equals(refund.getType())
                || !Constants.REFUND_STATUS_SHIPPED.equals(refund.getStatus())) {
            throw new BusinessException(409, "只有已寄回的退货申请才能确认收货");
        }

        Order order = orderRepository.findById(refund.getOrderId())
                .orElseThrow(() -> new BusinessException(404, "订单不存在"));
        OrderStatuses.requireTransition(order.getStatus(), OrderStatus.REFUNDED, "确认收货退款");

        List<OrderItem> items = new ArrayList<>(order.getItems());
        items.sort(Comparator.comparing(OrderItem::getProductId));

        lockCoupon(order);

        int completed = refundRepository.complete(refund.getId(),
                LocalDateTime.now(), normalizeNote(note));
        if (completed == 0) {
            throw new BusinessException(409, "售后申请状态已变化，请刷新后重试");
        }

        int rows = merchant
                ? orderRepository.transitionForShop(order.getId(), shopId,
                        OrderStatus.REFUNDED, Set.of(OrderStatus.RETURN_SHIPPED))
                : orderRepository.transitionAny(order.getId(),
                        OrderStatus.REFUNDED, Set.of(OrderStatus.RETURN_SHIPPED));
        OrderStatuses.ensureTransitioned(rows);

        restoreStock(order.getId(), items);
        returnCouponIfBatchTerminated(order);
        notificationService.notifyUser(order.getUserId(), "REFUND_COMPLETED",
                "退款已完成",
                "订单 #" + order.getId() + " 的退货已确认收货，退款完成，库存与优惠券已退回。",
                "/orders");
    }

    private OrderStatus parseOrigin(Refund refund) {
        if (refund.getOriginStatus() == null) {
            throw new BusinessException(409, "售后记录缺少原订单状态，请人工处理");
        }
        try {
            return OrderStatus.valueOf(refund.getOriginStatus());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(409, "售后记录原状态非法，请人工处理");
        }
    }

    /** 与取消订单一致：先锁券，再改状态，避免并发退款/取消互相等待 */
    private void lockCoupon(Order order) {
        if (order.getUserCouponId() != null && order.getCheckoutNo() != null) {
            userCouponRepository.findByIdForUpdate(order.getUserCouponId());
        }
    }

    /**
     * 回补库存：先按 skuId 升序回到具体规格，再同步商品聚合库存。
     * 回补失败只记日志不中断退款流程——钱已经退了，库存异常不能把人卡住。
     */
    private void restoreStock(Long orderId, List<OrderItem> items) {
        List<OrderItem> ordered = new ArrayList<>(items);
        ordered.sort(Comparator.comparing(OrderItem::getSkuId));
        for (OrderItem item : ordered) {
            int restored = skuRepository.restoreStock(item.getSkuId(), item.getQuantity());
            if (restored == 0) {
                log.warn("退款回补库存失败，SKU 可能已删除：orderId={}, skuId={}",
                        orderId, item.getSkuId());
                continue;
            }
            productRepository.increaseTotalStock(item.getProductId(), item.getQuantity());
        }
    }

    /** 同批次订单全部终止（取消或退款）后才退券 */
    private void returnCouponIfBatchTerminated(Order refundedOrder) {
        Long userCouponId = refundedOrder.getUserCouponId();
        String checkoutNo = refundedOrder.getCheckoutNo();
        if (userCouponId == null || checkoutNo == null) {
            return;
        }
        userCouponRepository.returnIfBatchTerminated(userCouponId, refundedOrder.getUserId(), checkoutNo, TERMINAL_STATUSES);
    }

    private PageResult<RefundView> pageOf(Page<Refund> page) {
        List<Long> orderIds = page.getContent().stream()
                .map(Refund::getOrderId).distinct().toList();
        Map<Long, Order> orders = orderRepository.findAllById(orderIds).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity()));
        List<RefundView> views = page.getContent().stream()
                .map(refund -> RefundView.from(refund, orders.get(refund.getOrderId())))
                .toList();
        return PageResult.of(page, views);
    }

    private String normalizeStatus(String status) {
        String normalized = status.trim().toUpperCase();
        if (!Constants.REFUND_STATUS_PENDING.equals(normalized)
                && !Constants.REFUND_STATUS_APPROVED.equals(normalized)
                && !Constants.REFUND_STATUS_SHIPPED.equals(normalized)
                && !Constants.REFUND_STATUS_REFUNDED.equals(normalized)
                && !Constants.REFUND_STATUS_REJECTED.equals(normalized)) {
            throw new BusinessException(400, "非法售后状态：" + status);
        }
        return normalized;
    }

    private String normalizeNote(String note) {
        return note == null ? null : note.trim();
    }
}
