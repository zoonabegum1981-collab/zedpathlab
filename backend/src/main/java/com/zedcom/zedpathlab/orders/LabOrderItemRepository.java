package com.zedcom.zedpathlab.orders;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface LabOrderItemRepository extends JpaRepository<LabOrderItem,UUID>{List<LabOrderItem> findAllByOrderId(UUID orderId);}