package com.example.docapprovalflow.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "approval_matrices")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalMatrix {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String department;

    @Column(name = "min_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal minAmount;

    @Column(name = "max_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal maxAmount;

    @Column(name = "sequence_step", nullable = false)
    private Integer sequenceStep;

    @Column(name = "approver_email", nullable = false)
    private String approverEmail;

    public boolean isAmountWithinThreshold(BigDecimal amount) {
        if (amount == null) {
            return false;
        }
        return amount.compareTo(minAmount) >= 0 && amount.compareTo(maxAmount) <= 0;
    }
}
