package io.github.omarsherifsayed.tajweed.business.mosque.client;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** Builds the Overpass client with an identifying User-Agent, as its usage policy asks. */
@Configuration
public class OverpassClientConfig {

    /** The User-Agent: the app and where it is published — no person's details. */
    static final String USER_AGENT = "tajweed-backend (github.com/Omar-Sherif-Sayed/tajweed-backend)";

    /** Creates the configuration. */
    public OverpassClientConfig() {
        // no state
    }

    /**
     * The Overpass client.
     *
     * @param properties the settings
     * @return the client
     */
    @Bean
    public OverpassClient overpassClient(OsmProperties properties) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(properties.timeout())
                .build());
        factory.setReadTimeout(properties.timeout());
        RestClient restClient = RestClient.builder()
                .baseUrl(properties.overpassUrl())
                .requestFactory(factory)
                .defaultHeader("User-Agent", USER_AGENT)
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build()
                .createClient(OverpassClient.class);
    }
}
