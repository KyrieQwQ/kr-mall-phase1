package com.kr.mall;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * KR 商城后端启动类。
 * <p>
 * 运行该 main 方法即可启动内嵌 Tomcat，默认端口 8088。
 * JPA 会根据 entity 包下的实体自动创建/更新数据库表（ddl-auto=update）。
 * <p>
 * @EnableScheduling 用于"超时未支付订单自动关闭"（OrderTimeoutJob），
 * 否则未支付订单会永久占用库存。
 */
@SpringBootApplication
@EnableScheduling
public class MallApplication {

    public static void main(String[] args) {
        SpringApplication.run(MallApplication.class, args);
    }

}
