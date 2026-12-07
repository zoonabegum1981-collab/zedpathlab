package com.zedcom.zedpathlab.reports;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface ReportAuthorizationRepository extends JpaRepository<ReportAuthorization,UUID>{List<ReportAuthorization> findAllByOrderIdOrderByReportVersionDesc(UUID orderId);}