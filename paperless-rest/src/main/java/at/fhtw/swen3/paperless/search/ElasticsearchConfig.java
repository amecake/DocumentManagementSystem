package at.fhtw.swen3.paperless.search;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class ElasticsearchConfig {

    /**
     * Talks to the REST API of Elasticsearch, so the application does not depend on the version of a client library.
     * Short timeouts: a slow index must not block the search, the service falls back to the titles.
     */
    @Bean
    public RestClient elasticsearchRestClient(@Value("${elasticsearch.url}") String url) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
    }
}
