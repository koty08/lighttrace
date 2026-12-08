package com.lighttrace.api.audit.repository;

import com.lighttrace.api.audit.domain.AuditLhr;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLhrRepository extends JpaRepository<AuditLhr, String> {

}
