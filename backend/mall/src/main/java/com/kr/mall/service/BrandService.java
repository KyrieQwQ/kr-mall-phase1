package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.dto.BrandRequest;
import com.kr.mall.dto.BrandView;
import com.kr.mall.entity.Brand;
import com.kr.mall.repository.BrandRepository;
import com.kr.mall.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 品牌服务：买家端只看到 ACTIVE 的品牌，后台可维护全部。
 */
@Service
public class BrandService {

    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;

    public BrandService(BrandRepository brandRepository, ProductRepository productRepository) {
        this.brandRepository = brandRepository;
        this.productRepository = productRepository;
    }

    /** 买家端品牌列表（品牌馆入口、筛选面板） */
    @Transactional(readOnly = true)
    public List<BrandView> listActive() {
        return brandRepository.findByStatusOrderBySortAscIdAsc(Brand.STATUS_ACTIVE).stream()
                .map(BrandView::from)
                .toList();
    }

    /** 买家端品牌详情：停用的品牌对买家不可见 */
    @Transactional(readOnly = true)
    public BrandView getActive(Long brandId) {
        return brandRepository.findById(brandId)
                .filter(brand -> Brand.STATUS_ACTIVE.equals(brand.getStatus()))
                .map(BrandView::from)
                .orElseThrow(() -> new BusinessException(404, "品牌不存在"));
    }

    /** 后台：全部品牌 */
    @Transactional(readOnly = true)
    public List<BrandView> listAll() {
        return brandRepository.findAllByOrderBySortAscIdAsc().stream().map(BrandView::from).toList();
    }

    @Transactional
    public Brand create(BrandRequest request) {
        if (brandRepository.findByName(request.name().trim()).isPresent()) {
            throw new BusinessException(409, "品牌名已存在：" + request.name().trim());
        }
        Brand brand = new Brand();
        apply(brand, request);
        return brandRepository.save(brand);
    }

    @Transactional
    public Brand update(Long brandId, BrandRequest request) {
        Brand brand = brandRepository.findById(brandId)
                .orElseThrow(() -> new BusinessException(404, "品牌不存在"));
        if (brandRepository.existsByNameAndIdNot(request.name().trim(), brandId)) {
            throw new BusinessException(409, "品牌名已存在：" + request.name().trim());
        }
        apply(brand, request);
        return brand;
    }

    @Transactional
    public void delete(Long brandId) {
        Brand brand = brandRepository.findById(brandId)
                .orElseThrow(() -> new BusinessException(404, "品牌不存在"));
        if (productRepository.countByBrandId(brandId) > 0) {
            throw new BusinessException(409, "该品牌下还有商品，不能删除，请先停用");
        }
        brandRepository.delete(brand);
    }

    private void apply(Brand brand, BrandRequest request) {
        String status = request.status() == null ? Brand.STATUS_ACTIVE : request.status().trim();
        if (!Brand.STATUS_ACTIVE.equals(status) && !Brand.STATUS_INACTIVE.equals(status)) {
            throw new BusinessException(400, "品牌状态只能是 ACTIVE 或 INACTIVE");
        }
        brand.setName(request.name().trim());
        brand.setLogo(request.logo());
        brand.setDescription(request.description());
        brand.setSort(request.sort() == null ? 0 : request.sort());
        brand.setStatus(status);
    }
}
