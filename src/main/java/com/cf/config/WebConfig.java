package com.cf.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * Web 相关配置（实现 WebMvcConfigurer 接口即可“定制”Spring MVC 的行为）。
 *
 * <p>这里做了三件事：</p>
 * <ol>
 *   <li>注册登录拦截器 AuthInterceptor，并排除不需要登录的公开接口</li>
 *   <li>把上传目录 ./upload 映射成 /api/files/** 的访问地址（用来显示头像）</li>
 *   <li>配置跨域（CORS），方便前端直连后端调试</li>
 * </ol>
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private AuthInterceptor authInterceptor;

    /** 上传目录，来自 application.yml 的 cf.upload-dir */
    @Value("${cf.upload-dir}")
    private String uploadDir;

    /** 注册拦截器 */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                // 拦截所有 /api 开头的接口
                .addPathPatterns("/api/**")
                // 但下面这些“公开接口”不需要登录就能访问：
                .excludePathPatterns(
                        "/api/captcha",             // 获取图形验证码
                        "/api/auth/login",          // 用户登录
                        "/api/auth/register",       // 用户注册
                        "/api/auth/checkusername",  // 注册时检查用户名是否可用
                        "/api/admin/login",         // 管理员登录
                        "/api/files/**"             // 访问上传的头像等文件
                );
    }

    /** 静态资源映射：把磁盘上的 upload 目录暴露成 /api/files/xxx 这样的网址 */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            // 首次启动时目录可能还不存在，先创建出来
            dir.mkdirs();
        }
        // 得到的格式类似 file:D:/web/cf2-back/upload/（末尾斜杠很重要）
        String location = dir.getAbsoluteFile().toURI().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/api/files/**")
                .addResourceLocations(location);
    }

    /** 跨域配置：允许前端（如 http://localhost:5173）携带 Cookie 访问本后端 */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")   // 允许任意来源（配合 allowCredentials 需要使用 Pattern 写法）
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
