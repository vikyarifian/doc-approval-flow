package com.example.docapprovalflow.repository;

import com.example.docapprovalflow.model.ApprovalLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApprovalLogRepository extends JpaRepository<ApprovalLog, Long> {
    
    List<ApprovalLog> findByDocumentRequestIdOrderByDecisionTimestampAsc(Long documentRequestId);
    
    List<ApprovalLog> findByDocumentRequestIdOrderBySequenceStepAsc(Long documentRequestId);
}
