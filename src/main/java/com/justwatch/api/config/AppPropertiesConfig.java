package com.justwatch.api.config;

import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationPropertiesScan(basePackages = "com.justwatch.api.config")
public class AppPropertiesConfig {
	
}
