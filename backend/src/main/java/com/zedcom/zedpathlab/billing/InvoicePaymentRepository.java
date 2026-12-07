package com.zedcom.zedpathlab.billing;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface InvoicePaymentRepository extends JpaRepository<InvoicePayment,UUID>{List<InvoicePayment> findAllByInvoiceId(UUID invoiceId);}