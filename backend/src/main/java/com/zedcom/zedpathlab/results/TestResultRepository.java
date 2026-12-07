package com.zedcom.zedpathlab.results;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface TestResultRepository extends JpaRepository<TestResult,UUID>{List<TestResult> findAllByOrderItemIdIn(Collection<UUID> orderItemIds);boolean existsByOrderItemId(UUID orderItemId);}