package ru.practicum.stats.client;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;

@Configuration
public class StatsClientConfig {

    @Bean("statsLoadBalancedRestTemplate")
    @LoadBalanced
    public RestTemplate statsLoadBalancedRestTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory("http://stats-server"));
        return restTemplate;
    }
}
