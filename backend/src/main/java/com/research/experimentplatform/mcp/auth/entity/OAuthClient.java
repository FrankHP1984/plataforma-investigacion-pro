package com.research.experimentplatform.mcp.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "oauth_client")
public class OAuthClient {

    @Id
    private String clientId;

    private String redirectUris;

    private String tokenEndpointAuthMethod;

    private Instant createdAt;

    protected OAuthClient() {
    }

    public OAuthClient(String clientId, String redirectUris, String tokenEndpointAuthMethod) {
        this.clientId = clientId;
        this.redirectUris = redirectUris;
        this.tokenEndpointAuthMethod = tokenEndpointAuthMethod;
        this.createdAt = Instant.now();
    }

    public String getClientId() {
        return clientId;
    }

    public String getRedirectUris() {
        return redirectUris;
    }

    public String getTokenEndpointAuthMethod() {
        return tokenEndpointAuthMethod;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
