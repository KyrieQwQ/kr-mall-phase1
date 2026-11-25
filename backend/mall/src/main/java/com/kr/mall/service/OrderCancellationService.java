package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderItem;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.UserCouponRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 订单取消：回补库存 + 退回优惠券。
 * <p>
 * 从 Controller 抽出来，是为了让"用户主动取消"和"超时自动关单"复用同一段逻辑，
 * 避免两条链路行为不一致（这是之前把逻辑写在 Controller 里的直接后果）。
 * <p>
 * 幂等性依赖 {@link OrderRepository#transitionForUser} 的条件 UPDATE：
 * 只有真正把状态改成 CANCELLED 的那一次调用才会回补库存，
 * 并发取消 / 重复取消都不会二次加库存。
 */
@Service
public class OrderCancellationService {

    private static final Logger log = LoggerFactory.getLogger(OrderCancellationService.class);

    /** 视为「订单已终止」的状态：取消与退款成功都会释放同批次优惠券 */
    private static final Set<OrderStatus> TERMINAL_STATUSES =
            Set.of(OrderStatus.CANCELLED, OrderStatus.REFUNDED);

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductSkuRepository skuRepository;
    private final UserCouponRepository userCouponRepository;

    public OrderCancellationService(OrderRepository orderRepository,
                                    ProductRepository productRepository,
                                    ProductSkuRepository skuRepository,
                                    UserCouponRepository userCouponRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.userCouponRepository = userCouponRepository;
    }

    /**
     * 用户主动取消：只能取消自己的订单。
     *
     * @throws BusinessException 订单不存在/不属于该用户(403)、状态不可取消(409)
     */
    @Transactional
    public Order cancelForUser(Long orderId, Long userId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new BusinessException(403, "订单不存在或无权访问"));
        cancel(order, userId);
        return orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new BusinessException(500, "订单状态更新后查询失败"));
    }

    /**
     * 系统超时关单：只处理仍处于 PENDING 的订单。
     *
     * @return true 表示本次调用完成了取消
     */
    @Transactional
    public boolean cancelBySystem(Long orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING) {
            return false;
        }
        cancel(order, null);
        return true;
    }

    /**
     * 取消主体逻辑。
     *
     * @param userId 为 null 表示系统操作（超时关单），不做归属校验
     */
    private void cancel(Order order, Long userId) {
        Set<OrderStatus> cancellable = OrderStatus.cancellable();
        OrderStatuses.requireTransition(order.getStatus(), OrderStatus.CANCELLED, "取消");

        // 先锁券，再改订单状态：
        // 同一批次的多笔订单被并发取消时，所有事务都按「券 -> 订单」的固定顺序加锁，
        // 既不会死锁，也能保证最后一定有一方看到「整批已取消」并把券退回。
        lockCouponForCancellation(order);

        // 先取明细，条件 UPDATE 会清空持久化上下文；
        // 按 skuId 排序回补，多个并发取消不会以相反顺序锁 SKU 行
        List<OrderItem> items = new ArrayList<>(order.getItems());
        items.sort(Comparator.comparing(OrderItem::getSkuId));

        int rows = (userId == null)
                ? orderRepository.transitionAny(order.getId(), OrderStatus.CANCELLED, cancellable)
                : orderRepository.transitionForUser(order.getId(), userId, OrderStatus.CANCELLED, cancellable);
        OrderStatuses.ensureTransitioned(rows);

        // 状态迁移成功才回补库存，保证"取消成功"与"库存加回"一一对应
        for (OrderItem item : items) {
            int restored = skuRepository.restoreStock(item.getSkuId(), item.getQuantity());
            if (restored == 0) {
                log.warn("回补库存失败，SKU 可能已删除：orderId={}, skuId={}",
                        order.getId(), item.getSkuId());
                continue;
            }
            // 聚合库存同步加回，只做展示，失败不影响售后结果
            productRepository.increaseTotalStock(item.getProductId(), item.getQuantity());
        }

        returnCouponIfBatchCancelled(order);
    }

    /**
     * 取消前对优惠券行加排他锁（若本单使用了券）。
     * <p>
     * 锁在事务结束时自动释放；后续的库存回补与退券判断都在同一事务内完成。
     */
    private void lockCouponForCancellation(Order order) {
        if (order.getUserCouponId() != null && order.getCheckoutNo() != null) {
            userCouponRepository.findByIdForUpdate(order.getUserCouponId());
        }
    }

    /**
     * 退回优惠券：只有同一结算批次（checkoutNo）的全部订单都已取消时才退回。
     * <p>
     * 原因：一次结算可能按店铺拆成多笔订单，优惠已按比例分摊到各单。
     * 若只取消了其中一笔就退券，用户会"既保留其他订单的优惠、又拿回券"，形成资损。
     */
    private void returnCouponIfBatchCancelled(Order cancelled) {
        Long userCouponId = cancelled.getUserCouponId();
        String checkoutNo = cancelled.getCheckoutNo();
        if (userCouponId == null || checkoutNo == null) {
            return;
        }
        // 把「是否整批取消」的判断和「改回 UNUSED」合并成一条条件 UPDATE：
        // 并发取消同一批次时由数据库行锁串行化，避免两个事务都看不到对方的提交。
        int returned = userCouponRepository.returnIfBatchTerminated(
                userCouponId, cancelled.getUserId(), checkoutNo, TERMINAL_STATUSES);
        if (returned == 0) {
            log.debug("优惠券未退回（批次仍有未取消订单或券状态不是 USED）：orderId={}, checkoutNo={}",
                    cancelled.getId(), checkoutNo);
        }
    }
}
