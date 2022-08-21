package com.example.docapprovalflow.model;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "approval_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_request_id", nullable = false)
    private DocumentRequest documentRequest;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "decision_timestamp", nullable = false)
    private LocalDateTime decisionTimestamp;

    @Column(name = "approver_email", nullable = false)
    private String approverEmail;

    @Column(name = "comments")
    private String comments;

    @Column(name = "sequence_step")
    private Integer sequenceStep;

    @PrePersist
    protected void onCreate() {
        if (decisionTimestamp == null) {
            decisionTimestamp = LocalDateTime.now();
        }
    }
}