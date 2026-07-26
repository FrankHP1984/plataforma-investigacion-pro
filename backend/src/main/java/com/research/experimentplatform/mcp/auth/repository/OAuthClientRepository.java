package com.research.experimentplatform.mcp.auth.repository;

import com.research.experimentplatform.mcp.auth.entity.OAuthClient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthClientRepository extends JpaRepository<OAuthClient, String> {
}
