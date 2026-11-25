package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.CategoryRequest;
import com.kr.mall.dto.CategoryView;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.ProductSaveRequest;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.UserView;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 平台管理员服务：商品、分类、订单、用户、店铺。
 * <p>
 * 与旧实现的区别：
 * <ul>
 *     <li>所有列表分页，禁止 findAll() 全表返回；</li>
 *     <li>状态等枚举值做白名单校验，不接受前端传入任意字符串；</li>
 *     <li>管理员不能封禁其他管理员，也不能绕过取消接口把订单改成 CANCELLED（否则库存不回补）。</li>
 * </ul>
 */
@Service
public class AdminService {

    private static final Set<String> USER_STATUSES =
            Set.of(Constants.USER_STATUS_ACTIVE, Constants.USER_STATUS_BANNED);
    private static final Set<String> SHOP_STATUSES =
            Set.of(Constants.SHOP_STATUS_ACTIVE, Constants.SHOP_STATUS_CLOSED,
                    Constants.SHOP_STATUS_PENDING, Constants.SHOP_STATUS_REJECTED);

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductQueryService productQueryService;
    private final ProductWriteService productWriteService;
    private final OrderViewAssembler orderViewAssembler;
    private final NotificationService notificationService;

    public AdminService(OrderRepository orderRepository,
                        UserRepository userRepository,
                        ShopRepository shopRepository,
                        CategoryRepository categoryRepository,
                        ProductRepository productRepository,
                        ProductQueryService productQueryService,
                        ProductWriteService productWriteService,
                        OrderViewAssembler orderViewAssembler,
                        NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.productQueryService = productQueryService;
        this.productWriteService = productWriteService;
        this.orderViewAssembler = orderViewAssembler;
        this.notificationService = notificationService;
    }

    // ---------------- 商品 ----------------

    public PageResult<ProductView> products(int page, int size) {
        return productQueryService.listForAdmin(page, size);
    }

    public ProductView addProduct(ProductSaveRequest request) {
        return productQueryService.view(productWriteService.createForAdmin(request));
    }

    public ProductView updateProduct(Long productId, ProductSaveRequest request) {
        return productQueryService.view(productWriteService.updateForAdmin(productId, request));
    }

    public void deleteProduct(Long productId) {
        productWriteService.deleteForAdmin(productId);
    }

    // ---------------- 分类 ----------------

    /** 分类列表 + 每个分类的商品数（一次 group by 查询，不在前端统计） */
    @Transactional(readOnly = true)
    public List<CategoryView> categories() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : productRepository.countGroupByCategory()) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(c -> CategoryView.from(c, counts.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional
    public Category addCategory(CategoryRequest request) {
        // 平台新增的是公共分类（shopId = null）
        return categoryRepository.save(Category.of(request.name(), request.icon(), null));
    }

    @Transactional
    public Category updateCategory(Long categoryId, CategoryRequest request) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(404, "分类不存在"));
        category.setName(request.name().trim());
        category.setIcon(request.icon());
        // 不修改 shopId：平台管理员编辑不应把商家私有分类变成公共分类
        // 托管实体由脏检查落库，不额外 save
        return category;
    }

    @Transactional
    public void deleteCategory(Long categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new BusinessException(404, "分类不存在");
        }
        // 先把关联商品置为未分类，避免删除后出现悬空 categoryId
        productRepository.clearCategory(categoryId);
        categoryRepository.deleteById(categoryId);
    }

    // ---------------- 订单 ----------------

    @Transactional(readOnly = true)
    public PageResult<OrderView> orders(String status, int page, int size) {
        Page<Order> orders;
        if (status == null || status.isBlank()) {
            orders = orderRepository.findAll(Paging.of(page, size));
        } else {
            orders = orderRepository.findByStatus(OrderStatuses.parse(status), Paging.of(page, size));
        }
        return orderViewAssembler.assemblePage(orders);
    }

    /**
     * 修改订单状态。
     * <p>
     * 不允许改成 CANCELLED：取消必须走用户侧取消链路，否则库存不会回补、优惠券不会退回。
     */
    @Transactional
    public void updateOrderStatus(Long orderId, String status) {
        OrderStatus target = OrderStatuses.parse(status);
        if (target == OrderStatus.CANCELLED
                || target == OrderStatus.REFUNDING
                || target == OrderStatus.REFUNDED
                || target == OrderStatus.RETURNING
                || target == OrderStatus.RETURN_SHIPPED) {
            throw new BusinessException(400, "取消、退款与退货请走对应接口，以保证库存与优惠券正确处理");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException(404, "订单不存在"));
        OrderStatus current = order.getStatus();
        OrderStatuses.requireTransition(current, target, "变更为「" + target.getLabel() + "」");
        int rows = orderRepository.transitionAny(orderId, target, Set.of(current));
        OrderStatuses.ensureTransitioned(rows);
    }

    // ---------------- 用户 ----------------

    @Transactional(readOnly = true)
    public PageResult<UserView> users(int page, int size) {
        Page<User> users = userRepository.findAll(Paging.of(page, size));
        return PageResult.of(users, UserView::from);
    }

    @Transactional
    public void updateUserStatus(Long userId, String status) {
        String normalized = normalizeStatus(status, USER_STATUSES);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(404, "用户不存在"));
        if (Constants.ROLE_ADMIN.equals(user.getRole())) {
            throw new BusinessException(403, "不能修改管理员账号状态");
        }
        user.setStatus(normalized);
        // 托管实体由脏检查落库，不额外 save
    }

    // ---------------- 店铺 ----------------

    @Transactional(readOnly = true)
    public PageResult<Shop> shops(int page, int size) {
        return PageResult.of(shopRepository.findAll(Paging.of(page, size)));
    }

    @Transactional
    public void updateShopStatus(Long shopId, String status) {
        String normalized = normalizeStatus(status, SHOP_STATUSES);
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(404, "店铺不存在"));
        shop.setStatus(normalized);
        // 托管实体由脏检查落库，不额外 save
        notifyShopStatus(shop, normalized);
    }

    /** 店铺审核 / 关停结果通过站内通知告诉商家 */
    private void notifyShopStatus(Shop shop, String status) {
        String type;
        String title;
        String content;
        if (Constants.SHOP_STATUS_ACTIVE.equals(status)) {
            type = "SHOP_APPROVED";
            title = "店铺审核已通过";
            content = "店铺「" + shop.getName() + "」已通过审核，可以开始上架商品。";
        } else if (Constants.SHOP_STATUS_REJECTED.equals(status)) {
            type = "SHOP_REJECTED";
            title = "店铺审核未通过";
            content = "店铺「" + shop.getName() + "」未通过审核，请联系平台客服了解原因。";
        } else if (Constants.SHOP_STATUS_CLOSED.equals(status)) {
            type = "SHOP_CLOSED";
            title = "店铺已关停";
            content = "店铺「" + shop.getName() + "」已被平台关停，请联系平台客服。";
        } else {
            type = "SHOP_PENDING";
            title = "店铺待审核";
            content = "店铺「" + shop.getName() + "」正在等待平台审核。";
        }
        notificationService.notifyMerchant(shop.getId(), type, title, content, "/merchant");
    }

    // ---------------- 内部 ----------------

    private String normalizeStatus(String status, Set<String> allowed) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw new BusinessException(400, "非法状态：" + status);
        }
        return normalized;
    }
}
