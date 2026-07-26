package com.research.experimentplatform.mcp.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "investigador_clave")
public class InvestigadorClave {

    @Id
    private String supabaseId;

    private String pitKey;

    private Instant createdAt;

    protected InvestigadorClave() {
    }

    public InvestigadorClave(String supabaseId, String pitKey) {
        this.supabaseId = supabaseId;
        this.pitKey = pitKey;
        this.createdAt = Instant.now();
    }

    public String getSupabaseId() {
        return supabaseId;
    }

    public String getPitKey() {
        return pitKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
