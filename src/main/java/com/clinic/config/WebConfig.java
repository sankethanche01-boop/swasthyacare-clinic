package com.clinic.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Exposes locally uploaded prescription files (PDF/PNG/JPG) under /uploads/prescriptions/**.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String prescriptionsDir;

    public WebConfig(@Value("${clinic.uploads.prescriptions-dir:uploads/prescriptions}") String prescriptionsDir) {
        this.prescriptionsDir = prescriptionsDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path absoluteDir = Paths.get(prescriptionsDir).toAbsolutePath().normalize();
        String location = absoluteDir.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/uploads/prescriptions/**")
                .addResourceLocations(location);
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/login").setViewName("forward:/login.html");
        registry.addViewController("/register").setViewName("forward:/register.html");
        registry.addViewController("/account").setViewName("forward:/register.html");
    }
}
