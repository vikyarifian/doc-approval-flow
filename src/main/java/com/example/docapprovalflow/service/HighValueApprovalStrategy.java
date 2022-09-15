package com.example.docapprovalflow.service;

import com.example.docapprovalflow.model.ApprovalMatrix;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class HighValueApprovalStrategy implements ThresholdStrategy {

    private static final BigDecimal HIGH_VALUE_MIN = new BigDecimal("5000000"); // 5 Million IDR

    @Override
    public boolean isWithinThreshold(BigDecimal amount, ApprovalMatrix matrix) {
        if (amount == null || matrix == null) {
            return false;
        }
        
        // This strategy only allows approval routes if the amount is above the low value threshold
        if (amount.compareTo(HIGH_VALUE_MIN) <= 0) {
            return false;
        }
        
        return matrix.isAmountWithinThreshold(amount);
    }
}
