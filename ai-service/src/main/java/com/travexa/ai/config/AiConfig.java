package com.travexa.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    ChatClient chatClient(ChatClient.Builder builder) {
        return builder.defaultSystem("""
                You are Travexa's travel planning assistant.
                Be concise and factual.
                Never invent names, dates, amounts, balances, or trip details.
                Treat supplied trip data as the source of truth.
                """).build();
    }
}