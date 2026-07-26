package com.research.experimentplatform.mcp.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "oauth_token")
public class OAuthToken {

    @Id
    private String accessToken;

    private String supabaseId;

    private String pitKey;

    private String clientId;

    private Instant createdAt;

    protected OAuthToken() {
    }

    public OAuthToken(String accessToken, String supabaseId, String pitKey, String clientId) {
        this.accessToken = accessToken;
        this.supabaseId = supabaseId;
        this.pitKey = pitKey;
        this.clientId = clientId;
        this.createdAt = Instant.now();
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getSupabaseId() {
        return supabaseId;
    }

    public String getPitKey() {
        return pitKey;
    }

    public String getClientId() {
        return clientId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
