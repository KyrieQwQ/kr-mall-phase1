package com.kr.mall.config;

import com.kr.mall.entity.User;
import com.kr.mall.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 首启管理员引导。
 * <p>
 * 生产库不加载演示数据，因此部署后没有账号可以登录后台。运维在环境变量里给出
 * {@code BOOTSTRAP_ADMIN_USERNAME} 与 {@code BOOTSTRAP_ADMIN_PASSWORD} 后，
 * 应用启动时会创建这个管理员；同名账号已存在则什么都不做（可以安全地重复启动）。
 * <p>
 * 两个变量都不填时本类什么都不做——开发环境的演示账号来自 data.sql，不需要它。
 * <p>
 * 这是一个「一次性」入口：创建完就应该把环境变量删掉，避免口令长期留在编排文件里。
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminBootstrap(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          org.springframework.core.env.Environment environment) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = trimToNull(environment.getProperty("app.bootstrap.admin-username"));
        this.password = trimToNull(environment.getProperty("app.bootstrap.admin-password"));
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (username == null || password == null) {
            return;
        }
        if (password.length() < 8) {
            log.warn("忽略管理员引导：BOOTSTRAP_ADMIN_PASSWORD 少于 8 位");
            return;
        }
        if (userRepository.findByUsername(username).isPresent()) {
            log.info("管理员 {} 已存在，跳过引导", username);
            return;
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setNickname("管理员");
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        userRepository.save(admin);

        log.warn("已创建初始管理员 {}。请立即登录后台修改口令，并从部署配置中删除 "
                + "BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD", username);
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
