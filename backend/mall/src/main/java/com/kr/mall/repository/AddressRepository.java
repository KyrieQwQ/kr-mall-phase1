package com.kr.mall.repository;

import com.kr.mall.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 收货地址数据访问层。 */
public interface AddressRepository extends JpaRepository<Address, Long> {

    List<Address> findByUserIdOrderByIsDefaultDesc(Long userId);

    /** 下单时必须用它取地址，防止把他人地址写进自己的订单 */
    Optional<Address> findByIdAndUserId(Long id, Long userId);

    /** 取消默认标记：一条 UPDATE 完成，避免逐条加载再写回 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Address a set a.isDefault = false where a.userId = :userId and a.isDefault = true")
    int clearDefault(@Param("userId") Long userId);

    long countByUserId(Long userId);
}
