package com.example.docapprovalflow.service;

import com.example.docapprovalflow.model.ApprovalMatrix;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

public interface ThresholdStrategy {
    
    boolean isWithinThreshold(BigDecimal amount, ApprovalMatrix matrix);
    
    @Component
    class DefaultThresholdStrategy implements ThresholdStrategy {
        
        @Override
        public boolean isWithinThreshold(BigDecimal amount, ApprovalMatrix matrix) {
            if (amount == null || matrix == null) {
                return false;
            }
            return matrix.isAmountWithinThreshold(amount);
        }
    }
}
