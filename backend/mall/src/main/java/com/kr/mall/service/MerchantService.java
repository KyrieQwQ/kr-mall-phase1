package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.CategoryRequest;
import com.kr.mall.dto.MerchantDashboardView;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.ProductSaveRequest;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.ShopUpdateRequest;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.Shop;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ShopRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * 商家自治后台服务。
 * <p>
 * 数据隔离的唯一原则：所有查询/写入都带当前登录商家的 shopId，
 * shopId 只来自拦截器反查数据库的结果，绝不相信前端传参。
 */
@Service
public class MerchantService {

    /** 计入销售额的订单状态（不包含待支付与已取消） */
    private static final Set<OrderStatus> REVENUE_STATUSES = Set.of(
            OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.COMPLETED);

    private final OrderRepository orderRepository;
    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductQueryService productQueryService;
    private final ProductWriteService productWriteService;
    private final OrderViewAssembler orderViewAssembler;

    public MerchantService(OrderRepository orderRepository,
                           ShopRepository shopRepository,
                           CategoryRepository categoryRepository,
                           ProductRepository productRepository,
                           ProductQueryService productQueryService,
                           ProductWriteService productWriteService,
                           OrderViewAssembler orderViewAssembler) {
        this.orderRepository = orderRepository;
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.productQueryService = productQueryService;
        this.productWriteService = productWriteService;
        this.orderViewAssembler = orderViewAssembler;
    }

    /** 仪表盘：订单数 + 累计销售额，全部由数据库聚合 */
    @Transactional(readOnly = true)
    public MerchantDashboardView dashboard(Long shopId) {
        long orderCount = orderRepository.countByShopId(shopId);
        BigDecimal revenue = orderRepository.sumAmountByShopIdAndStatusIn(shopId, REVENUE_STATUSES);
        return new MerchantDashboardView(orderCount, revenue == null ? BigDecimal.ZERO : revenue);
    }

    // ---------------- 商品 ----------------

    public PageResult<ProductView> products(Long shopId, int page, int size) {
        return productQueryService.listForMerchant(shopId, page, size);
    }

    public ProductView addProduct(Long shopId, ProductSaveRequest request) {
        return productQueryService.view(productWriteService.createForMerchant(shopId, request));
    }

    public ProductView updateProduct(Long shopId, Long productId, ProductSaveRequest request) {
        return productQueryService.view(productWriteService.updateForMerchant(shopId, productId, request));
    }

    public void deleteProduct(Long shopId, Long productId) {
        productWriteService.deleteForMerchant(shopId, productId);
    }

    // ---------------- 订单 ----------------

    @Transactional(readOnly = true)
    public PageResult<OrderView> orders(Long shopId, String status, int page, int size) {
        Page<Order> orders;
        if (status == null || status.isBlank()) {
            orders = orderRepository.findByShopId(shopId, Paging.of(page, size));
        } else {
            orders = orderRepository.findByShopIdAndStatus(
                    shopId, OrderStatuses.parse(status), Paging.of(page, size));
        }
        return orderViewAssembler.assemblePage(orders);
    }

    /** 发货：PAID -> SHIPPED，条件 UPDATE 保证重复点击只有一次生效 */
    @Transactional
    public void ship(Long shopId, Long orderId) {
        Order order = orderRepository.findByIdAndShopId(orderId, shopId)
                .orElseThrow(() -> new BusinessException(403, "订单不存在或无权访问"));
        OrderStatuses.requireTransition(order.getStatus(), OrderStatus.SHIPPED, "发货");
        int rows = orderRepository.transitionForShop(
                orderId, shopId, OrderStatus.SHIPPED, Set.of(OrderStatus.PAID));
        OrderStatuses.ensureTransitioned(rows);
    }

    // ---------------- 店铺 ----------------

    @Transactional(readOnly = true)
    public Shop shop(Long shopId) {
        return requireShop(shopId);
    }

    private Shop requireShop(Long shopId) {
        return shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(404, "店铺不存在"));
    }

    /** 只允许改展示信息；店铺状态由平台管理员控制 */
    @Transactional
    public Shop updateShop(Long shopId, ShopUpdateRequest request) {
        Shop shop = requireShop(shopId);
        shop.setName(request.name().trim());
        shop.setLogo(request.logo());
        shop.setDescription(request.description());
        // 托管实体由脏检查落库，不额外 save
        return shop;
    }

    // ---------------- 分类 ----------------

    @Transactional(readOnly = true)
    public List<Category> categories(Long shopId) {
        return categoryRepository.findByShopIdIsNullOrShopIdOrderByIdAsc(shopId);
    }

    @Transactional
    public Category addCategory(Long shopId, CategoryRequest request) {
        return categoryRepository.save(Category.of(request.name(), request.icon(), shopId));
    }

    /** 只能删自己店铺的私有分类；公共分类和别家分类一律拒绝 */
    @Transactional
    public void deleteCategory(Long shopId, Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(404, "分类不存在"));
        if (category.getShopId() == null || !category.getShopId().equals(shopId)) {
            throw new BusinessException(403, "无法删除公共分类或其他店铺的分类");
        }
        if (productRepository.countByCategoryId(categoryId) > 0) {
            throw new BusinessException(400, "该分类下还有商品，请先调整商品分类");
        }
        categoryRepository.delete(category);
    }
}
