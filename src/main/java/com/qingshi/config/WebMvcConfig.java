package com.qingshi.config;

import com.qingshi.item.config.ItemImageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final ItemImageProperties itemImageProperties;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/error");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path storageDir = Paths.get(itemImageProperties.getStorageDir()).toAbsolutePath().normalize();
        String location = storageDir.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        String publicBaseUrl = itemImageProperties.getPublicBaseUrl();
        String resourcePattern = "/uploads/items/**";
        if (publicBaseUrl != null && publicBaseUrl.startsWith("/")) {
            resourcePattern = publicBaseUrl.endsWith("/")
                    ? publicBaseUrl + "**"
                    : publicBaseUrl + "/**";
        }
        registry.addResourceHandler(resourcePattern)
                .addResourceLocations(location);
    }
}
