package com.zedcom.zedpathlab.patient;
import java.util.*;import org.springframework.data.domain.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface PatientRepository extends JpaRepository<Patient,UUID>{
 Page<Patient> findAllByTenantId(UUID tenantId,Pageable pageable);
 Optional<Patient> findByIdAndTenantId(UUID id,UUID tenantId);
 boolean existsByTenantIdAndPatientNumber(UUID tenantId,String patientNumber);
}