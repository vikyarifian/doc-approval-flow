package com.example.docapprovalflow.service;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class StrategyFactory {

    private final LowValueApprovalStrategy lowValueStrategy;
    private final HighValueApprovalStrategy highValueStrategy;
    private final ThresholdStrategy.DefaultThresholdStrategy defaultStrategy;

    public StrategyFactory(
            LowValueApprovalStrategy lowValueStrategy,
            HighValueApprovalStrategy highValueStrategy,
            ThresholdStrategy.DefaultThresholdStrategy defaultStrategy) {
        this.lowValueStrategy = lowValueStrategy;
        this.highValueStrategy = highValueStrategy;
        this.defaultStrategy = defaultStrategy;
    }

    public ThresholdStrategy getStrategy(BigDecimal amount) {
        if (amount == null) {
            return defaultStrategy;
        }

        BigDecimal threshold = new BigDecimal("5000000");
        if (amount.compareTo(threshold) <= 0) {
            return lowValueStrategy;
        } else {
            return highValueStrategy;
        }
    }
}
