package com.example.docapprovalflow.service;

import com.example.docapprovalflow.model.ApprovalMatrix;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class LowValueApprovalStrategy implements ThresholdStrategy {

    private static final BigDecimal LOW_VALUE_LIMIT = new BigDecimal("5000000"); // 5 Million IDR

    @Override
    public boolean isWithinThreshold(BigDecimal amount, ApprovalMatrix matrix) {
        if (amount == null || matrix == null) {
            return false;
        }
        
        // This strategy only allows approval routes if the amount is within the low value threshold
        if (amount.compareTo(LOW_VALUE_LIMIT) > 0) {
            return false;
        }
        
        return matrix.isAmountWithinThreshold(amount);
    }
}
