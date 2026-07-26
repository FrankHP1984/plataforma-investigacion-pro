package com.research.experimentplatform.mcp.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "oauth_code")
public class OAuthCode {

    @Id
    private String code;

    private String clientId;

    private String redirectUri;

    private String codeChallenge;

    private String codeChallengeMethod;

    private String supabaseId;

    private String pitKey;

    private Instant expiresAt;

    private boolean used;

    protected OAuthCode() {
    }

    public OAuthCode(String code, String clientId, String redirectUri, String codeChallenge,
            String codeChallengeMethod, String supabaseId, String pitKey, Instant expiresAt) {
        this.code = code;
        this.clientId = clientId;
        this.redirectUri = redirectUri;
        this.codeChallenge = codeChallenge;
        this.codeChallengeMethod = codeChallengeMethod;
        this.supabaseId = supabaseId;
        this.pitKey = pitKey;
        this.expiresAt = expiresAt;
        this.used = false;
    }

    public String getCode() {
        return code;
    }

    public String getClientId() {
        return clientId;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public String getCodeChallenge() {
        return codeChallenge;
    }

    public String getCodeChallengeMethod() {
        return codeChallengeMethod;
    }

    public String getSupabaseId() {
        return supabaseId;
    }

    public String getPitKey() {
        return pitKey;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isUsed() {
        return used;
    }

    public void markUsed() {
        this.used = true;
    }
}
