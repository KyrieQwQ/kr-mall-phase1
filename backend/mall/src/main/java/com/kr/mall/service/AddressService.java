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
}
