package com.zedcom.zedpathlab.billing;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface InvoiceLineRepository extends JpaRepository<InvoiceLine,UUID>{List<InvoiceLine> findAllByInvoiceId(UUID invoiceId);}