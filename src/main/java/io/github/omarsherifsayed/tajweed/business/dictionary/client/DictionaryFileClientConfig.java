package io.github.omarsherifsayed.tajweed.business.dictionary.client;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryProperties;
import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Builds the {@link DictionaryFileClient} on {@code RestClient}, with the address and time-out of
 * {@code tajweed.dictionary.*}.
 */
@Configuration
public class DictionaryFileClientConfig {

    /**
     * Created by Spring.
     */
    public DictionaryFileClientConfig() {
        // no state
    }

    /**
     * The client.
     *
     * @param properties the address and the time-out
     * @return the HTTP interface, ready to call
     */
    @Bean
    public DictionaryFileClient dictionaryFileClient(DictionaryProperties properties) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(properties.timeout())
                .build());
        factory.setReadTimeout(properties.timeout());
        RestClient restClient = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build()
                .createClient(DictionaryFileClient.class);
    }
}
