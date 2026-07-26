package com.research.experimentplatform.mcp.auth.repository;

import com.research.experimentplatform.mcp.auth.entity.InvestigadorClave;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestigadorClaveRepository extends JpaRepository<InvestigadorClave, String> {
}
