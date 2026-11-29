package at.fhtw.swen3.paperless.indexer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class ElasticsearchConfig {

    /** Talks to the REST API of Elasticsearch, so the application does not depend on the version of a client library. */
    @Bean
    public RestClient elasticsearchRestClient(@Value("${elasticsearch.url}") String url) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // indexing waits until the document is searchable (refresh=wait_for), which can take a moment
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        return RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
    }
}
