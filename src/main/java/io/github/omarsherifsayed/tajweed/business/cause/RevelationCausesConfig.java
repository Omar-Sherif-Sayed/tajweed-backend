package io.github.omarsherifsayed.tajweed.business.cause;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Makes the list of places ready once, when the application starts.
 */
@Configuration
public class RevelationCausesConfig {

    /**
     * The list of places.
     *
     * @return the list
     */
    @Bean
    RevelationCauses revelationCauses() {
        return RevelationCauses.read();
    }
}
