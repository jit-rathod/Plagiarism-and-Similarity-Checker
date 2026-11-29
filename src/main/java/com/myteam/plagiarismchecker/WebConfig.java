package com.myteam.plagiarismchecker;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Hooks the history-saving interceptor onto the two existing check endpoints.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final CheckHistoryInterceptor checkHistoryInterceptor;

    public WebConfig(CheckHistoryInterceptor checkHistoryInterceptor) {
        this.checkHistoryInterceptor = checkHistoryInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(checkHistoryInterceptor)
                .addPathPatterns("/check", "/check-ai");
    }
}
