package com.example.ragchatbot.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.bedrock.BedrockAnthropicMessageChatModel;
import dev.langchain4j.model.bedrock.BedrockTitanEmbeddingModel;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;

import java.time.Duration;

/**
 * AWS Bedrock 및 pgvector 연동 설정
 * application.yml에서 모델 및 설정 읽어옴
 */
@Configuration
public class BedrockConfig {

    private static final Logger logger = LoggerFactory.getLogger(BedrockConfig.class);

    @Value("${aws.region:us-east-1}")
    private String awsRegion;

    @Value("${aws.bedrock.embedding-model-id}")
    private String embeddingModelId;

    @Value("${aws.bedrock.llm-model-id}")
    private String llmModelId;

    // PostgreSQL 설정
    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    @Value("${spring.datasource.username}")
    private String datasourceUsername;

    @Value("${spring.datasource.password}")
    private String datasourcePassword;

    /**
     * AWS Bedrock Claude Chat Model
     * application.yml의 llm-model-id 사용
     */
    @Bean
    public ChatLanguageModel chatLanguageModel() {
        logger.info("Initializing Bedrock Claude Model: {}", llmModelId);

        return BedrockAnthropicMessageChatModel.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .model(llmModelId)  // ← application.yml에서 읽음
                .temperature(0.7)
                .maxTokens(2000)
                .timeout(Duration.ofSeconds(60))
                .build();
    }

    /**
     * AWS Bedrock Titan Embedding Model
     * application.yml의 embedding-model-id 사용
     */
    @Bean
    public EmbeddingModel embeddingModel() {
        logger.info("Initializing Bedrock Titan Embedding Model: {}", embeddingModelId);

        return BedrockTitanEmbeddingModel.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .model(embeddingModelId)  // ← application.yml에서 읽음
                .dimensions(1024)
                .build();
    }

    /**
     * pgvector 기반 EmbeddingStore
     * LangChain4j 전용 테이블 사용
     */
    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        logger.info("Initializing PgVector EmbeddingStore");

        // jdbc:postgresql://localhost:5432/ragdb 파싱
        String cleanUrl = datasourceUrl.replace("jdbc:postgresql://", "");
        String[] parts = cleanUrl.split("/");
        String hostPort = parts[0];
        String database = parts.length > 1 ? parts[1] : "ragdb";

        String[] hostPortParts = hostPort.split(":");
        String host = hostPortParts[0];
        int port = hostPortParts.length > 1 ? Integer.parseInt(hostPortParts[1]) : 5432;

        logger.info("Connecting to pgvector: {}:{}/{}", host, port, database);

        return PgVectorEmbeddingStore.builder()
                .host(host)
                .port(port)
                .database(database)
                .user(datasourceUsername)
                .password(datasourcePassword)
                .table("langchain4j_embeddings") // ← 별도 테이블 사용!
                .dimension(1024)
                .createTable(true) // ← LangChain4j가 자동 생성
                .dropTableFirst(false)
                .build();
    }
}