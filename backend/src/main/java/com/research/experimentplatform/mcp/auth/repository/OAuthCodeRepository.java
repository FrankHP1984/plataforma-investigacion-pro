package com.research.experimentplatform.mcp.auth.repository;

import com.research.experimentplatform.mcp.auth.entity.OAuthCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthCodeRepository extends JpaRepository<OAuthCode, String> {
}
