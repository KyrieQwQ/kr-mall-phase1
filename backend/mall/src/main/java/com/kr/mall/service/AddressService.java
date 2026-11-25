package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.dto.AddressRequest;
import com.kr.mall.entity.Address;
import com.kr.mall.repository.AddressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 收货地址服务。
 * <p>
 * 默认地址的互斥通过一条 UPDATE 完成；同时限制单用户地址数量，避免被脚本刷爆表。
 */
@Service
public class AddressService {

    private static final int MAX_ADDRESSES = 20;

    private final AddressRepository addressRepository;

    public AddressService(AddressRepository addressRepository) {
        this.addressRepository = addressRepository;
    }

    @Transactional(readOnly = true)
    public List<Address> list(Long userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDesc(userId);
    }

    @Transactional
    public Address add(Long userId, AddressRequest request) {
        long existingCount = addressRepository.countByUserId(userId);
        if (existingCount >= MAX_ADDRESSES) {
            throw new BusinessException(400, "最多只能保存 " + MAX_ADDRESSES + " 个收货地址");
        }

        boolean makeDefault = Boolean.TRUE.equals(request.isDefault()) || existingCount == 0;
        if (makeDefault) {
            // 一条 UPDATE 清掉旧默认，避免逐条加载再写回
            addressRepository.clearDefault(userId);
        }

        Address address = new Address();
        address.setUserId(userId);
        address.setReceiver(request.receiver().trim());
        address.setPhone(request.phone().trim());
        address.setDetail(request.detail().trim());
        address.setIsDefault(makeDefault);
        return addressRepository.save(address);
    }

    /** 修改地址：只能改自己的；勾选默认时先清掉其它默认 */
    @Transactional
    public Address update(Long userId, Long addressId, AddressRequest request) {
        Address address = requireOwned(userId, addressId);
        if (Boolean.TRUE.equals(request.isDefault()) && !Boolean.TRUE.equals(address.getIsDefault())) {
            addressRepository.clearDefault(userId);
            address.setIsDefault(true);
        }
        address.setReceiver(request.receiver().trim());
        address.setPhone(request.phone().trim());
        address.setDetail(request.detail().trim());
        // 托管实体由脏检查落库，不额外 save
        return address;
    }

    /** 删除地址；删掉的如果是默认地址，把剩下的第一个设为默认，避免结算时没有可选项 */
    @Transactional
    public void delete(Long userId, Long addressId) {
        Address address = requireOwned(userId, addressId);
        boolean wasDefault = Boolean.TRUE.equals(address.getIsDefault());
        addressRepository.delete(address);
        if (wasDefault) {
            addressRepository.findByUserIdOrderByIsDefaultDesc(userId).stream()
                    .findFirst()
                    .ifPresent(next -> {
                        addressRepository.clearDefault(userId);
                        next.setIsDefault(true);
                        addressRepository.save(next);
                    });
        }
    }

    private Address requireOwned(Long userId, Long addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new BusinessException(403, "地址不存在或无权访问"));
    }
}
