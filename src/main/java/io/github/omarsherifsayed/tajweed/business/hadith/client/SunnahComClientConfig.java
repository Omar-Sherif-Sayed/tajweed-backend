package io.github.omarsherifsayed.tajweed.business.hadith.client;

import io.github.omarsherifsayed.tajweed.business.hadith.scheduler.SunnahComProperties;
import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Builds the {@link SunnahComClient} on {@code RestClient}, with the address, the key and the time-out of
 * {@code tajweed.sunnah-com.*}. The key is sent in the {@code X-API-Key} header only, and never logged.
 */
@Configuration
public class SunnahComClientConfig {

    /**
     * Created by Spring.
     */
    public SunnahComClientConfig() {
        // no state
    }

    /**
     * The client.
     *
     * @param properties the address, the key and the time-out
     * @return the HTTP interface, ready to call (without a key every call answers 401, and the sync does not call)
     */
    @Bean
    public SunnahComClient sunnahComClient(SunnahComProperties properties) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(properties.timeout())
                .build());
        factory.setReadTimeout(properties.timeout());
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(factory)
                .defaultHeader("User-Agent", "tajweed-backend (github.com/Omar-Sherif-Sayed/tajweed-backend)");
        if (properties.hasKey()) {
            builder.defaultHeader("X-API-Key", properties.apiKey());
        }
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(builder.build())).build()
                .createClient(SunnahComClient.class);
    }
}
