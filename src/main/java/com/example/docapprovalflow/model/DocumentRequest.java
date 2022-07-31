package com.example.docapprovalflow.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Entity
@Table(name = "document_requests")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String department;

    @Embedded
    private MonetaryAmount amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentStatus status;

    @Column(name = "current_step")
    private Integer currentStep = 1;

    @Column(name = "pdf_path")
    private String pdfPath;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (currentStep == null) {
            currentStep = 1;
        }
    }

    public enum DocumentStatus {
        DRAFT, PENDING, APPROVED, REJECTED
    }

    @Embeddable
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonetaryAmount {
        @Column(name = "amount", precision = 15, scale = 2)
        private BigDecimal value;

        public String toRupiahFormat() {
            if (value == null) {
                return "Rp 0";
            }
            return "Rp " + String.format(Locale.US, "%,.0f", value).replace(',', '.');
        }
    }
}