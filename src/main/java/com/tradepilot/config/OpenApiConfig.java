
package com.tradepilot.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI tradePilotOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("TradePilot AI API")
                        .description(
                                "REST API documentation for TradePilot AI. " +
                                "Includes market analysis, historical backtesting, " +
                                "paper trading, portfolio risk management, " +
                                "and performance analytics. " +
                                "The application operates in PAPER mode."
                        )
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("TradePilot AI")
                                .url("https://github.com/Fkhansherani/tradepilot-ai"))
                        .license(new License()
                                .name("Educational Project")
                        )
                );
    }
}
