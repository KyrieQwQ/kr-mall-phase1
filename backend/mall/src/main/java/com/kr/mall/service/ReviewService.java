package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.ReviewRequest;
import com.kr.mall.dto.ReviewView;
import com.kr.mall.dto.ReviewableOrderView;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.Review;
import com.kr.mall.entity.User;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ReviewRepository;
import com.kr.mall.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品评价服务。
 * <p>
 * 评价内容是对外公开的，必须校验：评分 1~5、内容非空且有长度上限、商品存在；
 * 如果前端传了 orderId，还要确认该订单属于当前用户且确实包含该商品，防止伪造购买记录。
 */
@Service
public class ReviewService {

    /** 允许评价的订单状态：已支付之后（含已支付、已发货、已完成） */
    private static final Set<OrderStatus> REVIEWABLE_STATUSES = Set.of(
            OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.COMPLETED);

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public ReviewService(ReviewRepository reviewRepository,
                         ProductRepository productRepository,
                         OrderRepository orderRepository,
                         UserRepository userRepository) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
    }

    /**
     * 公开评价列表：只返回展示需要的字段。
     * <p>
     * 昵称一次批量查回，不做逐条查询；账号已注销的评价回落为「已注销用户」。
     */
    @Transactional(readOnly = true)
    public PageResult<ReviewView> list(Long productId, int page, int size) {
        var reviews = reviewRepository.findByProductId(productId, Paging.of(page, size, Paging.ID_DESC));
        List<Long> userIds = reviews.getContent().stream()
                .map(Review::getUserId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> nicknames = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId,
                        user -> user.getNickname() == null ? "匿名用户" : user.getNickname(),
                        (a, b) -> a));
        Function<Review, ReviewView> mapper = review -> new ReviewView(review.getId(),
                review.getUserId() == null ? "匿名用户"
                        : nicknames.getOrDefault(review.getUserId(), "已注销用户"),
                review.getRating(), review.getContent(), review.getCreatedAt());
        return PageResult.of(reviews, mapper);
    }

    @Transactional
    public void add(Long userId, ReviewRequest request) {
        productRepository.findById(request.productId())
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));

        Order order = orderRepository.findByIdAndUserId(request.orderId(), userId)
                .orElseThrow(() -> new BusinessException(403, "订单不存在或无权访问"));
        boolean containsProduct = order.getItems().stream()
                .anyMatch(item -> request.productId().equals(item.getProductId()));
        if (!containsProduct) {
            throw new BusinessException(400, "该订单中不包含此商品");
        }
        if (!REVIEWABLE_STATUSES.contains(order.getStatus())) {
            throw new BusinessException(400, "订单支付后才能评价");
        }
        if (reviewRepository.existsByUserIdAndOrderIdAndProductId(
                userId, request.orderId(), request.productId())) {
            throw new BusinessException(400, "该订单中的商品已评价过");
        }

        Review review = new Review();
        review.setUserId(userId);
        review.setProductId(request.productId());
        review.setOrderId(request.orderId());
        review.setRating(request.rating());
        review.setContent(request.content().trim());
        reviewRepository.save(review);
    }

    /** 当前用户对某商品可评价的订单：已支付及之后，且尚未评价 */
    @Transactional(readOnly = true)
    public List<ReviewableOrderView> reviewableOrders(Long userId, Long productId) {
        return orderRepository.findReviewableOrders(userId, productId, REVIEWABLE_STATUSES).stream()
                .map(row -> new ReviewableOrderView(
                        row.getOrderId(), row.getCreatedAt(), row.getProductName()))
                .toList();
    }
}
