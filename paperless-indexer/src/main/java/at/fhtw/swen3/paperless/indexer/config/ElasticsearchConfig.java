package at.fhtw.swen3.paperless.indexer.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ElasticsearchConfig {

    /** The official Elasticsearch Java client; Spring closes it when the application stops. */
    @Bean
    public ElasticsearchClient elasticsearchClient(@Value("${elasticsearch.url}") String url) {
        return ElasticsearchClient.of(builder -> builder.host(url));
    }
}
