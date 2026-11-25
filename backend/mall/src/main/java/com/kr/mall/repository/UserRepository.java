package com.kr.mall.repository;

import com.kr.mall.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 用户数据访问层。 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    /** 店铺对应的商家账号（当前一对一；多账号时取第一个） */
    Optional<User> findFirstByShopIdAndRole(Long shopId, String role);

    /** 按角色查询（用于给所有平台管理员发通知） */
    List<User> findByRole(String role);

    /**
     * 登出：令牌版本原子 +1。
     * 用 UPDATE 而不是读改写，避免并发登出互相覆盖。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.tokenVersion = u.tokenVersion + 1 where u.id = :userId")
    int incrementTokenVersion(@Param("userId") Long userId);
}
