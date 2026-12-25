package io.github.omarsherifsayed.tajweed.business.dictionary.client;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryProperties;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Builds the {@link DictionaryFileClient} and the {@link WordRootFileClient} on {@code RestClient}, with the addresses and
 * time-outs of {@code tajweed.dictionary.*} and {@code tajweed.word-roots.*}.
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
     * The client of the books' files.
     *
     * @param properties the address and the time-out
     * @return the HTTP interface, ready to call
     */
    @Bean
    public DictionaryFileClient dictionaryFileClient(DictionaryProperties properties) {
        return client(DictionaryFileClient.class, properties.baseUrl(), properties.timeout());
    }

    /**
     * The client of the file of the words' roots.
     *
     * @param properties the address and the time-out
     * @return the HTTP interface, ready to call
     */
    @Bean
    public WordRootFileClient wordRootFileClient(WordRootProperties properties) {
        return client(WordRootFileClient.class, properties.url(), properties.timeout());
    }

    /**
     * Builds a client.
     *
     * @param type    the HTTP interface
     * @param address its address
     * @param timeout how long one file may take
     * @param <T>     the interface
     * @return the interface, ready to call
     */
    private static <T> T client(Class<T> type, String address, Duration timeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(timeout)
                .build());
        factory.setReadTimeout(timeout);
        RestClient restClient = RestClient.builder().baseUrl(address).requestFactory(factory).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build().createClient(type);
    }
}
