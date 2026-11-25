package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.dto.LoginRequest;
import com.kr.mall.dto.LoginResponse;
import com.kr.mall.dto.ProfileResponse;
import com.kr.mall.dto.RegisterRequest;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.repository.UserRepository;
import com.kr.mall.util.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 认证服务：注册 / 登录。
 * <p>
 * 从 Controller 下沉出来的原因：
 * <ul>
 *     <li>注册要同时写 shops 和 users，必须在一个事务里，否则商家账号可能没有店铺；</li>
 *     <li>口令校验、历史明文迁移属于业务规则，不应该散落在 HTTP 层；</li>
 *     <li>Controller 只负责接收 DTO 和返回 Result。</li>
 * </ul>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** BCrypt 哈希特征前缀（$2a$/$2b$/$2y$ + 2 位 cost），用于区分历史明文数据 */
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$");

    /**
     * 用户不存在时也跑一次 BCrypt，避免通过响应时间判断账号是否存在。
     * 每次启动随机生成，与任何真实账号的哈希无关（仓库中不保存固定哈希）。
     */
    private final String dummyHash;

    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final LoginThrottle loginThrottle;

    public AuthService(UserRepository userRepository,
                       ShopRepository shopRepository,
                       JwtUtil jwtUtil,
                       PasswordEncoder passwordEncoder,
                       LoginThrottle loginThrottle) {
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.loginThrottle = loginThrottle;
        // 只用于拉平登录耗时：cost 与真实账号一致（12），生成一次即可
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * 注册。
     * <p>
     * - 角色白名单：只允许 USER / MERCHANT，前端无法伪造 ADMIN；
     * - 商家入驻会自动创建一个空白店铺；
     * - 用户名唯一性由数据库唯一索引兜底，并发注册同一用户名时只会成功一个。
     */
    @Transactional
    public void register(RegisterRequest request) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException(400, "用户名已存在");
        }

        boolean merchant = Constants.ROLE_MERCHANT.equals(request.role());
        String role = merchant ? Constants.ROLE_MERCHANT : Constants.ROLE_USER;

        User user = new User();
        user.setUsername(username);
        // 口令只以 BCrypt 哈希入库，任何日志/响应都不出现明文
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setStatus(Constants.USER_STATUS_ACTIVE);

        if (merchant) {
            Shop shop = new Shop();
            shop.setName(username + " 的专属小店");
            shop.setDescription("欢迎光临本店！");
            // 商家入驻需要平台审核，通过前不能使用商家接口
            shop.setStatus(Constants.SHOP_STATUS_PENDING);
            shop = shopRepository.save(shop);
            user.setShopId(shop.getId());
            user.setNickname("店长-" + username);
        } else {
            user.setNickname("用户-" + username);
        }

        try {
            // flush 让唯一索引冲突在这里立刻暴露，而不是等到事务提交后
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // 并发注册同名用户：先查后插的窗口被唯一索引兜住
            throw new BusinessException(400, "用户名已被占用，请换一个");
        }
    }

    /**
     * 登录：返回 JWT 与基础身份信息。
     * <p>
     * 用户名不存在与口令错误返回同一句提示，避免账号枚举。
     */
    @Transactional
    public LoginResponse login(LoginRequest request, String clientIp) {
        String username = request.username().trim();
        // 先限流：超过失败上限时连 BCrypt 都不跑，直接 429
        loginThrottle.ensureAllowed(username, clientIp);

        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            // 固定耗时，降低通过响应时间枚举账号的可能性
            passwordEncoder.matches(request.password(), dummyHash);
            loginThrottle.recordFailure(username, clientIp);
            throw new BusinessException(400, "用户名或密码错误");
        }
        if (!verifyPassword(user, request.password())) {
            loginThrottle.recordFailure(username, clientIp);
            throw new BusinessException(400, "用户名或密码错误");
        }
        // 口令正确即视为本人操作，清空失败计数；封禁是权限问题，不计入撞库
        loginThrottle.clear(username, clientIp);
        if (Constants.USER_STATUS_BANNED.equals(user.getStatus())) {
            throw new BusinessException(403, "该账号已被封禁，请联系平台客服");
        }
        return new LoginResponse(
                jwtUtil.generateToken(user.getId(), user.getUsername(), user.getTokenVersion()),
                user.getId(),
                user.getNickname() == null ? user.getUsername() : user.getNickname(),
                user.getRole() == null ? Constants.ROLE_USER : user.getRole(),
                user.getShopId() == null ? 0L : user.getShopId(),
                shopStatusOf(user)
        );
    }

    /** 当前登录用户资料：商家后台用来刷新店铺审核状态 */
    @Transactional(readOnly = true)
    public ProfileResponse me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(401, "账号不存在，请重新登录"));
        return new ProfileResponse(
                user.getId(),
                user.getNickname() == null ? user.getUsername() : user.getNickname(),
                user.getRole() == null ? Constants.ROLE_USER : user.getRole(),
                user.getShopId() == null ? 0L : user.getShopId(),
                shopStatusOf(user));
    }

    /** 店铺状态；没有店铺返回 null */
    private String shopStatusOf(User user) {
        if (user.getShopId() == null) {
            return null;
        }
        return shopRepository.findById(user.getShopId())
                .map(Shop::getStatus)
                .orElse(null);
    }

    /**
     * 登出：令牌版本 +1，已签发的旧 Token 立即失效。
     * 这是服务端吊销，不依赖黑名单；代价是该账号在所有设备上都需要重新登录。
     */
    @Transactional
    public void logout(Long userId) {
        userRepository.incrementTokenVersion(userId);
    }

    /**
     * 校验口令，顺带完成历史明文数据的迁移。
     * <ol>
     *     <li>库中已是 BCrypt 哈希：用 matches 校验；</li>
     *     <li>库中是早期遗留的明文：定长比较通过后立即改写为 BCrypt 并落库；</li>
     *     <li>本方法不记录、不回显任何口令原文。</li>
     * </ol>
     */
    private boolean verifyPassword(User user, String rawPassword) {
        String stored = user.getPassword();
        if (stored == null || stored.isEmpty()) {
            return false;
        }
        if (BCRYPT_PATTERN.matcher(stored).find()) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        boolean legacyMatched = MessageDigest.isEqual(
                stored.getBytes(StandardCharsets.UTF_8),
                rawPassword.getBytes(StandardCharsets.UTF_8));
        if (!legacyMatched) {
            return false;
        }
        user.setPassword(passwordEncoder.encode(rawPassword));
        userRepository.save(user);
        log.warn("检测到明文口令账号，已在登录成功时迁移为 BCrypt：username={}", user.getUsername());
        return true;
    }
}
