package org.booking.repository;

import org.booking.domain.ProcessedRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProcessedRequestRepository extends JpaRepository<ProcessedRequest, Long> {

    // чтобы не выполнять одну и ту же операцию дважды при повторной доставке запроса
    Optional<ProcessedRequest> findByRequestIdAndOperation(String requestId, String operation);
}
