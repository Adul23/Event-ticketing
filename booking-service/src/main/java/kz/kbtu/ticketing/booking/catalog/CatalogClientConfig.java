package kz.kbtu.ticketing.booking.catalog;

import kz.kbtu.ticketing.booking.config.CatalogProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** RestClient from Boot's RestClient.Builder (so Boot's JSON and observation settings apply) + timeouts. */
@Configuration
public class CatalogClientConfig {

    @Bean
    CatalogClient catalogClient(RestClient.Builder builder, CatalogProperties properties) {
        return createClient(configure(builder, properties).build());
    }

    /** Separate step so a test can bind MockRestServiceServer to the configured builder. */
    static RestClient.Builder configure(RestClient.Builder builder, CatalogProperties properties) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        return builder.baseUrl(properties.baseUrl()).requestFactory(requestFactory);
    }

    static CatalogClient createClient(RestClient restClient) {
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(CatalogClient.class);
    }
}
