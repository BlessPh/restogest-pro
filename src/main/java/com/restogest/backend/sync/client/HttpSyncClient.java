package com.restogest.backend.sync.client;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import com.restogest.backend.sync.config.SyncProperties;
import java.net.URI;
import java.net.http.HttpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(prefix = "restogest.sync", name = "enabled", havingValue = "true")
public class HttpSyncClient implements SyncClient {
    private final RestClient client;

    public HttpSyncClient(SyncProperties properties) {
        validate(properties);
        HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(properties.connectTimeout())
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        client = RestClient.builder()
            .baseUrl(properties.targetUrl())
            .requestFactory(requestFactory)
            .defaultHeader("X-Restogest-Sync-Token", properties.token())
            .build();
    }

    @Override
    public SyncBatchResponse send(SyncBatchRequest request) {
        return client.post()
            .uri("/api/v1/sync/events")
            .contentType(MediaType.APPLICATION_JSON)
            .body(request)
            .retrieve()
            .body(SyncBatchResponse.class);
    }

    private void validate(SyncProperties properties) {
        if (properties.targetUrl() == null || properties.targetUrl().isBlank()) {
            throw new IllegalStateException("RESTOGEST_SYNC_TARGET_URL est obligatoire lorsque la synchronisation est active");
        }
        URI uri = URI.create(properties.targetUrl());
        boolean localHttp = "http".equalsIgnoreCase(uri.getScheme())
            && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
        if (!"https".equalsIgnoreCase(uri.getScheme())
            && !(properties.allowInsecureHttp() && localHttp)) {
            throw new IllegalStateException("La cible de synchronisation doit utiliser HTTPS");
        }
        if (properties.token() == null || properties.token().length() < 32) {
            throw new IllegalStateException("RESTOGEST_SYNC_TOKEN doit contenir au moins 32 caractères");
        }
    }
}
