
package com.mousamart.sellerservice.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class IdentityClient {

    private final RestClient restClient;
    private final String internalServiceKey;

    public IdentityClient(
            RestClient.Builder builder,
            @Value("${app.clients.identity-base-url}") String baseUrl,
            @Value("${app.security.internal-service-key}") String internalServiceKey) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();

        this.internalServiceKey = internalServiceKey;
    }

    public void grantSellerRole(Long accountId) {

        restClient.post()
                .uri("/internal/v1/accounts/{accountId}/roles/seller", accountId)
                .header(
                        "X-Internal-Service-Key",
                        internalServiceKey
                )
                .retrieve()
                .toBodilessEntity();
    }
}
