package com.research.experimentplatform.mcp.auth.repository;

import com.research.experimentplatform.mcp.auth.entity.OAuthToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthTokenRepository extends JpaRepository<OAuthToken, String> {
}
