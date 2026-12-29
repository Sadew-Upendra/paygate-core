package com.paygate.payment.repository;

import com.paygate.payment.domain.Refund;
import com.paygate.payment.domain.RefundStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RefundRepository extends JpaRepository<Refund, UUID> {

    List<Refund> findByPaymentIdOrderByCreatedAtAsc(UUID paymentId);

    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.paymentId = :paymentId and r.status in :statuses")
    long sumAmount(@Param("paymentId") UUID paymentId, @Param("statuses") Collection<RefundStatus> statuses);
}