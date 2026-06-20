package com.wateryes.sqllineage.infrastructure.config;

import com.wateryes.sqllineage.domain.shared.BusinessException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.wateryes.sqllineage.infrastructure.ai.DeepSeekAiResponseInterceptor;
import org.springframework.web.client.RestClient;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.cert.X509Certificate;

/**
 * Spring AI 配置
 * <p>
 * 支持 SSL 验证忽略开关（内网部署时无需证书），通过 {@code spring.ai.ignore-ssl-verification=true} 开启。
 *
 * @author wateryes
 */
@Configuration
public class SpringAiConfig {

    private static final Logger log = LoggerFactory.getLogger(SpringAiConfig.class);

    @Value("${spring.ai.ignore-ssl-verification:false}")
    private boolean ignoreSslVerification;

    /**
     * 如果配置了忽略 SSL 验证，在应用启动时注册全局信任所有证书的 TrustManager
     */
    @PostConstruct
    public void init() {
        if (ignoreSslVerification) {
            log.warn("⚠️ 已启用 SSL 证书验证忽略（仅用于内网测试环境）");
            disableSslVerification();
        }
    }

    /**
     * 全局忽略 SSL 证书验证
     */
    private void disableSslVerification() {
        try {
            TrustManager[] trustAllCerts = new TrustManager[]{
                    new X509TrustManager() {
                        public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                        public void checkClientTrusted(X509Certificate[] certs, String authType) { }
                        public void checkServerTrusted(X509Certificate[] certs, String authType) { }
                    }
            };

            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAllCerts, new java.security.SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);

            // 同时设置系统属性，覆盖 RestTemplate / OkHttp 等 HTTP 客户端
            System.setProperty("jdk.internal.httpclient.disableHostnameVerification", "true");
        } catch (Exception e) {
            log.error("禁用 SSL 验证失败", e);
            throw new BusinessException(com.wateryes.sqllineage.domain.shared.BizCode.INTERNAL_ERROR,
                    "禁用 SSL 验证失败: " + e.getMessage());
        }
    }

    /**
     * 供 Spring AI OpenAiChatAutoConfiguration 注入，挂载 DeepSeek 响应拦截器
     */
    @Bean
    @ConditionalOnMissingBean
    public RestClient.Builder restClientBuilder(DeepSeekAiResponseInterceptor deepSeekAiResponseInterceptor) {
        return RestClient.builder().requestInterceptor(deepSeekAiResponseInterceptor);
    }

    @Bean
    @ConditionalOnMissingBean(ChatClient.class)
    public ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.create(chatModel);
    }
}
