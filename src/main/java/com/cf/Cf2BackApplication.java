package com.cf;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * cf2-back 后端启动类。
 *
 * <p>@SpringBootApplication 是 Spring Boot 的“总开关”，它包含了三个注解的作用：</p>
 * <ul>
 *   <li>@Configuration：这个类可以声明配置</li>
 *   <li>@EnableAutoConfiguration：自动配置（看到依赖里有 web 就自动配 Tomcat，看到 jdbc 就自动配连接池）</li>
 *   <li>@ComponentScan：自动扫描 com.cf 包及其子包下的 @RestController、@Service 等类并创建对象</li>
 * </ul>
 *
 * <p>运行方式：在项目根目录执行（需要先设置 JAVA_HOME 指向 JDK 8）</p>
 * <pre>
 *   mvn spring-boot:run
 *   或者 mvn package 之后执行 java -jar target/cf2-back-1.0.0.jar
 * </pre>
 * 启动成功后接口地址是 http://127.0.0.1:8081/api/...
 */
@SpringBootApplication
public class Cf2BackApplication {

    public static void main(String[] args) {
        // 启动 Spring Boot 应用（内部会启动内嵌的 Tomcat 服务器）
        SpringApplication.run(Cf2BackApplication.class, args);
    }
}
