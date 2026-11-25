package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.MerchantDashboardView;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.ProductDetailView;
import com.kr.mall.dto.ProductSaveRequest;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.ShopUpdateRequest;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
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
    private final ProductRepository productRepository;
    private final ProductQueryService productQueryService;
    private final ProductWriteService productWriteService;
    private final OrderViewAssembler orderViewAssembler;

    public MerchantService(OrderRepository orderRepository,
                           ShopRepository shopRepository,
                           ProductRepository productRepository,
                           ProductQueryService productQueryService,
                           ProductWriteService productWriteService,
                           OrderViewAssembler orderViewAssembler) {
        this.orderRepository = orderRepository;
        this.shopRepository = shopRepository;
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

    /** 本店商品详情：用于后台编辑，跨店访问返回 403 */
    @Transactional(readOnly = true)
    public ProductDetailView productDetail(Long shopId, Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));
        if (shopId == null || !shopId.equals(product.getShopId())) {
            throw new BusinessException(403, "无权查看其他店铺的商品");
        }
        return productQueryService.detailForAdmin(productId);
    }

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
}
