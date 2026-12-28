package com.clinic.config;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

/**
 * Configures uploaded prescription serving, clean page route forwards, and smart caching:
 * - Cache /images/** for 7 days so SVG doctor portraits never flicker blank.
 * - Never cache HTML, JS, CSS, or /api/** responses so users never hit stale client code after deploys.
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
                .addResourceLocations(location)
                .setCacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate());

        registry.addResourceHandler("/images/**")
                .addResourceLocations("classpath:/static/images/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic());

        registry.addResourceHandler("/js/**")
                .addResourceLocations("classpath:/static/js/")
                .setCacheControl(CacheControl.noStore());

        registry.addResourceHandler("/css/**")
                .addResourceLocations("classpath:/static/css/")
                .setCacheControl(CacheControl.noStore());
    }

    @Bean
    public Filter noCacheHtmlAndApiFilter() {
        return (request, response, chain) -> {
            if (request instanceof HttpServletRequest req && response instanceof HttpServletResponse res) {
                String path = req.getRequestURI();
                if (path.equals("/")
                        || path.endsWith(".html")
                        || path.equals("/login")
                        || path.equals("/register")
                        || path.equals("/account")
                        || path.startsWith("/api/")
                        || path.startsWith("/js/")
                        || path.startsWith("/css/")) {
                    res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
                    res.setHeader("Pragma", "no-cache");
                    res.setDateHeader("Expires", 0);
                }
            }
            chain.doFilter(request, response);
        };
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Unified single-URL flow: all entry paths serve index.html (Create Account -> Login -> Home)
        registry.addViewController("/login").setViewName("forward:/index.html");
        registry.addViewController("/login.html").setViewName("forward:/index.html");
        registry.addViewController("/register").setViewName("forward:/index.html");
        registry.addViewController("/register.html").setViewName("forward:/index.html");
        registry.addViewController("/account").setViewName("forward:/index.html");
    }
}
