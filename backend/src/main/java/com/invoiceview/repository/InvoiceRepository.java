package com.invoiceview.repository;

import com.invoiceview.model.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    @Query(value = "SELECT hashtextextended(:identity, 0) "
            + "FROM pg_advisory_xact_lock(hashtextextended(:identity, 0))", nativeQuery = true)
    Long lockDuplicateIdentity(@Param("identity") String identity);

    List<Invoice> findAllByBatchIdOrderByCreatedAtAsc(UUID batchId);

    Optional<Invoice> findFirstByIdNotAndVendorGstinIgnoreCaseAndInvoiceNumberNormalized(
            UUID id, String vendorGstin, String invoiceNumberNormalized);

    Optional<Invoice> findFirstByIdNotAndVendorNameNormalizedAndInvoiceNumberNormalized(
            UUID id, String vendorNameNormalized, String invoiceNumberNormalized);

    Optional<Invoice> findFirstByIdNotAndVendorGstinIgnoreCaseAndGrandTotalAndInvoiceDate(
            UUID id, String vendorGstin, BigDecimal grandTotal, LocalDate invoiceDate);

    Optional<Invoice> findFirstByIdNotAndVendorNameNormalizedAndGrandTotalAndInvoiceDate(
            UUID id, String vendorNameNormalized, BigDecimal grandTotal, LocalDate invoiceDate);
}
