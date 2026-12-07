package com.zedcom.zedpathlab.licensing;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface LicenseRecordRepository extends JpaRepository<LicenseRecord,UUID>{List<LicenseRecord> findAllByTenantIdOrderByIssuedAtDesc(UUID tenantId);}