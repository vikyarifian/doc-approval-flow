package com.example.docapprovalflow.repository;

import com.example.docapprovalflow.model.DocumentRequest;
import com.example.docapprovalflow.model.DocumentRequest.DocumentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentRequestRepository extends JpaRepository<DocumentRequest, Long> {

    List<DocumentRequest> findByStatus(DocumentStatus status);

    List<DocumentRequest> findByDepartment(String department);

    @Query("SELECT d FROM DocumentRequest d WHERE " +
           "(:status IS NULL OR d.status = :status) AND " +
           "(:department IS NULL OR d.department = :department) AND " +
           "(:title IS NULL OR LOWER(d.title) LIKE LOWER(CONCAT('%', :title, '%')))")
    List<DocumentRequest> searchDocuments(
            @Param("status") DocumentStatus status,
            @Param("department") String department,
            @Param("title") String title);
}
