package com.trinhthanh.marketplace.platform.internal.config;

import com.trinhthanh.marketplace.platform.internal.idempotency.IdempotentRequestResolver;
import com.trinhthanh.marketplace.platform.internal.json.MoneyJacksonModule;
import com.trinhthanh.marketplace.platform.internal.paging.PagingArgumentResolver;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** MVC plumbing: the {@code Money} JSON contract and paging parameter binding. */
@Configuration(proxyBeanMethods = false)
class WebConfiguration implements WebMvcConfigurer {

    /** Spring Boot registers every Jackson module bean on the application JSON mapper. */
    @Bean
    MoneyJacksonModule moneyJacksonModule() {
        return new MoneyJacksonModule();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new PagingArgumentResolver());
        resolvers.add(new IdempotentRequestResolver());
    }
}
