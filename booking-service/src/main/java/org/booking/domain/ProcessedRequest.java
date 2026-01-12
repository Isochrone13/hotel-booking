package org.booking.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "processed_requests",
        uniqueConstraints = {
                // чтобы requestId был уникален в рамках конкретной операции
                @UniqueConstraint(name = "uk_processed_request", columnNames = {"request_id", "operation"})
        }
)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class ProcessedRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, length = 80)
    private String requestId;

    @Column(name = "operation", nullable = false, length = 40)
    private String operation; // например: "CREATE_BOOKING"

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
