package com.example.docapprovalflow.service;

import com.example.docapprovalflow.model.ApprovalLog;

import com.example.docapprovalflow.model.ApprovalMatrix;
import com.example.docapprovalflow.model.DocumentRequest;
import com.example.docapprovalflow.repository.ApprovalLogRepository;
import com.example.docapprovalflow.repository.ApprovalMatrixRepository;
import com.example.docapprovalflow.repository.DocumentRequestRepository;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class DocumentService {

    @Autowired
    private DocumentRequestRepository documentRequestRepository;

    @Autowired
    private ApprovalMatrixRepository approvalMatrixRepository;

    @Autowired
    private ApprovalLogRepository approvalLogRepository;

    @Autowired
    private StrategyFactory strategyFactory;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    public DocumentRequest createDraft(String title, String department, BigDecimal amount, String pdfPath) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Nilai nominal dokumen harus lebih besar dari nol.");
        }
        DocumentRequest request = new DocumentRequest();
        request.setTitle(title);
        request.setDepartment(department);
        request.setAmount(new DocumentRequest.MonetaryAmount(amount));
        request.setStatus(DocumentRequest.DocumentStatus.DRAFT);
        request.setPdfPath(pdfPath);
        request.setCurrentStep(1);
        request.setCreatedAt(LocalDateTime.now());
        return documentRequestRepository.save(request);
    }

    public DocumentRequest submitDraft(Long id) {
        DocumentRequest request = documentRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dokumen tidak ditemukan dengan ID: " + id));

        if (request.getStatus() != DocumentRequest.DocumentStatus.DRAFT) {
            throw new IllegalStateException("Hanya dokumen berstatus DRAFT yang dapat diajukan.");
        }

        if (request.getAmount() == null || request.getAmount().getValue() == null || request.getAmount().getValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Nilai nominal dokumen tidak valid (harus lebih besar dari nol).");
        }

        List<ApprovalMatrix> matchingSteps = getMatchingSteps(request);
        if (matchingSteps.isEmpty()) {
            request.setStatus(DocumentRequest.DocumentStatus.APPROVED);
            request = documentRequestRepository.save(request);
            sendEmailSafe("finance@company.com", "Dokumen Disetujui Otomatis: " + request.getTitle(),
                    "Dokumen '" + request.getTitle() + "' tidak membutuhkan tahapan persetujuan nominal dan telah disetujui otomatis.");
            return request;
        }

        request.setStatus(DocumentRequest.DocumentStatus.PENDING);
        request.setCurrentStep(matchingSteps.get(0).getSequenceStep());
        request = documentRequestRepository.save(request);

        String nextApprover = matchingSteps.get(0).getApproverEmail();
        sendEmailSafe(nextApprover, "Perlu Persetujuan: " + request.getTitle(),
                "Dokumen '" + request.getTitle() + "' memerlukan persetujuan Anda pada Tahap " + request.getCurrentStep() + ".");

        return request;
    }

    public DocumentRequest approve(Long id, String approverEmail, String comments) {
        DocumentRequest request = documentRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dokumen tidak ditemukan dengan ID: " + id));

        if (request.getStatus() != DocumentRequest.DocumentStatus.PENDING) {
            throw new IllegalStateException("Dokumen tidak dalam proses persetujuan (PENDING).");
        }

        List<ApprovalMatrix> steps = getMatchingSteps(request);
        ApprovalMatrix currentMatrix = null;
        for (ApprovalMatrix m : steps) {
            if (m.getSequenceStep().equals(request.getCurrentStep())) {
                currentMatrix = m;
                break;
            }
        }

        if (currentMatrix == null) {
            throw new IllegalStateException("Tahapan persetujuan saat ini tidak valid.");
        }

        if (!currentMatrix.getApproverEmail().equalsIgnoreCase(approverEmail)) {
            throw new IllegalArgumentException("Anda tidak berhak menyetujui tahapan saat ini. Menunggu persetujuan dari: " + currentMatrix.getApproverEmail());
        }

        ApprovalLog logEntry = new ApprovalLog();
        logEntry.setDocumentRequest(request);
        logEntry.setAction("APPROVE");
        logEntry.setApproverEmail(approverEmail);
        logEntry.setComments(comments);
        logEntry.setSequenceStep(request.getCurrentStep());
        logEntry.setDecisionTimestamp(LocalDateTime.now());
        approvalLogRepository.save(logEntry);

        ApprovalMatrix nextMatrix = null;
        for (ApprovalMatrix m : steps) {
            if (m.getSequenceStep() > request.getCurrentStep()) {
                if (nextMatrix == null || m.getSequenceStep() < nextMatrix.getSequenceStep()) {
                    nextMatrix = m;
                }
            }
        }

        if (nextMatrix != null) {
            request.setCurrentStep(nextMatrix.getSequenceStep());
            request = documentRequestRepository.save(request);

            sendEmailSafe(nextMatrix.getApproverEmail(), "Perlu Persetujuan: " + request.getTitle(),
                    "Dokumen '" + request.getTitle() + "' membutuhkan persetujuan Anda untuk Tahap " + request.getCurrentStep() + ".");
        } else {
            request.setStatus(DocumentRequest.DocumentStatus.APPROVED);
            request = documentRequestRepository.save(request);

            sendEmailSafe("finance@company.com", "Dokumen DISETUJUI Sepenuhnya: " + request.getTitle(),
                    "Dokumen '" + request.getTitle() + "' telah selesai disetujui oleh semua pihak dan siap diproses.");
        }

        return request;
    }

    public DocumentRequest reject(Long id, String approverEmail, String comments) {
        if (comments == null || comments.trim().isEmpty()) {
            throw new IllegalArgumentException("Komentar penolakan wajib diisi (mandatory feedback).");
        }

        DocumentRequest request = documentRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dokumen tidak ditemukan dengan ID: " + id));

        if (request.getStatus() != DocumentRequest.DocumentStatus.PENDING) {
            throw new IllegalStateException("Dokumen tidak dalam proses persetujuan (PENDING).");
        }

        List<ApprovalMatrix> steps = getMatchingSteps(request);
        ApprovalMatrix currentMatrix = null;
        for (ApprovalMatrix m : steps) {
            if (m.getSequenceStep().equals(request.getCurrentStep())) {
                currentMatrix = m;
                break;
            }
        }

        if (currentMatrix == null) {
            throw new IllegalStateException("Tahapan persetujuan saat ini tidak valid.");
        }

        if (!currentMatrix.getApproverEmail().equalsIgnoreCase(approverEmail)) {
            throw new IllegalArgumentException("Anda tidak berhak menolak tahapan saat ini. Menunggu keputusan dari: " + currentMatrix.getApproverEmail());
        }

        ApprovalLog logEntry = new ApprovalLog();
        logEntry.setDocumentRequest(request);
        logEntry.setAction("REJECT");
        logEntry.setApproverEmail(approverEmail);
        logEntry.setComments(comments);
        logEntry.setSequenceStep(request.getCurrentStep());
        logEntry.setDecisionTimestamp(LocalDateTime.now());
        approvalLogRepository.save(logEntry);

        request.setStatus(DocumentRequest.DocumentStatus.REJECTED);
        request = documentRequestRepository.save(request);

        sendEmailSafe("finance@company.com", "Dokumen DITOLAK: " + request.getTitle(),
                "Dokumen '" + request.getTitle() + "' telah ditolak oleh " + approverEmail + " dengan alasan: " + comments);

        return request;
    }

    public List<ApprovalMatrix> getMatchingSteps(DocumentRequest request) { 
        if (request == null || request.getDepartment() == null || request.getAmount() == null) {
            return Collections.emptyList();
        }

        BigDecimal value = request.getAmount().getValue();
        List<ApprovalMatrix> matrices = approvalMatrixRepository.findByDepartmentOrderBySequenceStepAsc(request.getDepartment());

        ThresholdStrategy strategy = strategyFactory.getStrategy(value);
        List<ApprovalMatrix> matching = new ArrayList<>();
        for (ApprovalMatrix matrix : matrices) {
            if (strategy.isWithinThreshold(value, matrix)) {
                matching.add(matrix);
            }
        }
        return matching;
    }

    public DocumentRequest getDocument(Long id) {
        return documentRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dokumen tidak ditemukan dengan ID: " + id));
    }

    public List<DocumentRequest> getAllDocuments() {
        return documentRequestRepository.findAll();
    }

    public List<DocumentRequest> searchDocuments(DocumentRequest.DocumentStatus status, String department, String title) {
        return documentRequestRepository.searchDocuments(status, department, title);
    }

    public List<ApprovalLog> getApprovalLogs(Long documentRequestId) {
        return approvalLogRepository.findByDocumentRequestIdOrderByDecisionTimestampAsc(documentRequestId);
    }

    private void sendEmailSafe(String to, String subject, String body) { 
        if (mailSender == null) {
            System.out.println("Email Mock Dispatch [To: " + to + " | Subject: " + subject + "]: " + body);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("Gagal mengirim email ke " + to + ": " + e.getMessage());
        }
    }

    private String formatCurrencyInconsistent(BigDecimal val) {
        if (val == null) return "Rp 0";
        try {
            DecimalFormat df = (DecimalFormat) DecimalFormat.getCurrencyInstance(new Locale("id", "ID"));
            return df.format(val);
        } catch (Exception e) {
            return "Rp " + val.toString();
        }
    }

    public byte[] generatePdfSummary(Long id) {
        DocumentRequest docRequest = getDocument(id);
        List<ApprovalLog> logs = approvalLogRepository.findByDocumentRequestIdOrderByDecisionTimestampAsc(id);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 54, 36);
            PdfWriter writer = PdfWriter.getInstance(document, baos);

            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter writer, Document doc) {
                    PdfContentByte cb = writer.getDirectContentUnder();
                    try {
                        BaseFont bf = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
                        cb.saveState();
                        cb.beginText();
                        cb.setColorFill(new java.awt.Color(230, 230, 230));
                        cb.setFontAndSize(bf, 36);

                        String watermarkText = "DRAFT";
                        if (docRequest.getStatus() == DocumentRequest.DocumentStatus.APPROVED) {
                            watermarkText = "DISETUJUI / APPROVED";
                        } else if (docRequest.getStatus() == DocumentRequest.DocumentStatus.REJECTED) {
                            watermarkText = "DITOLAK / REJECTED";
                        } else if (docRequest.getStatus() == DocumentRequest.DocumentStatus.PENDING) {
                            watermarkText = "PROSES / PENDING";
                        }
                        cb.showTextAligned(Element.ALIGN_CENTER, watermarkText, 297, 421, 35);
                        cb.endText();
                        cb.restoreState();
                    } catch (Exception e) {
                        // ignore
                    }
                }
            });

            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, java.awt.Color.BLACK);
            Paragraph title = new Paragraph("RINGKASAN PERSETUJUAN DOKUMEN", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            Paragraph subtitle = new Paragraph("(DOCUMENT APPROVAL SUMMARY)", FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10, java.awt.Color.DARK_GRAY));
            subtitle.setAlignment(Element.ALIGN_CENTER);
            document.add(subtitle);

            document.add(new Paragraph(" "));

            PdfPTable detailsTable = new PdfPTable(2);
            detailsTable.setWidthPercentage(100);
            detailsTable.setSpacingBefore(10f);
            detailsTable.setSpacingAfter(20f);

            detailsTable.addCell(new PdfPCell(new Phrase("Judul Dokumen (Title):", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10))));
            detailsTable.addCell(new PdfPCell(new Phrase(docRequest.getTitle(), FontFactory.getFont(FontFactory.HELVETICA, 10))));

            detailsTable.addCell(new PdfPCell(new Phrase("Departemen (Department):", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10))));
            detailsTable.addCell(new PdfPCell(new Phrase(docRequest.getDepartment(), FontFactory.getFont(FontFactory.HELVETICA, 10))));

            detailsTable.addCell(new PdfPCell(new Phrase("Nilai Nominal (Amount):", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10))));
            String formattedAmt = formatCurrencyInconsistent(docRequest.getAmount() != null ? docRequest.getAmount().getValue() : null);
            detailsTable.addCell(new PdfPCell(new Phrase(formattedAmt, FontFactory.getFont(FontFactory.HELVETICA, 10))));

            detailsTable.addCell(new PdfPCell(new Phrase("Status Saat Ini (Current Status):", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10))));
            detailsTable.addCell(new PdfPCell(new Phrase(docRequest.getStatus().toString(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10))));

            detailsTable.addCell(new PdfPCell(new Phrase("Tanggal Pengajuan (Created At):", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10))));
            detailsTable.addCell(new PdfPCell(new Phrase(docRequest.getCreatedAt() != null ? docRequest.getCreatedAt().toString() : "-", FontFactory.getFont(FontFactory.HELVETICA, 10))));

            document.add(detailsTable);

            document.add(new Paragraph("RIWAYAT PERSETUJUAN (APPROVAL HISTORY LOGS)", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12)));
            document.add(new Paragraph(" "));

            PdfPTable logsTable = new PdfPTable(5);
            logsTable.setWidthPercentage(100);
            logsTable.setWidths(new float[]{10f, 25f, 15f, 25f, 25f});

            logsTable.addCell(new PdfPCell(new Phrase("Step", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9))));
            logsTable.addCell(new PdfPCell(new Phrase("Approver Email", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9))));
            logsTable.addCell(new PdfPCell(new Phrase("Action", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9))));
            logsTable.addCell(new PdfPCell(new Phrase("Decision Time", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9))));
            logsTable.addCell(new PdfPCell(new Phrase("Comments", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9))));

            for (ApprovalLog log : logs) {
                logsTable.addCell(new PdfPCell(new Phrase(log.getSequenceStep() != null ? log.getSequenceStep().toString() : "-", FontFactory.getFont(FontFactory.HELVETICA, 9))));
                logsTable.addCell(new PdfPCell(new Phrase(log.getApproverEmail(), FontFactory.getFont(FontFactory.HELVETICA, 9))));
                logsTable.addCell(new PdfPCell(new Phrase(log.getAction(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9))));
                logsTable.addCell(new PdfPCell(new Phrase(log.getDecisionTimestamp() != null ? log.getDecisionTimestamp().toString() : "-", FontFactory.getFont(FontFactory.HELVETICA, 9))));
                logsTable.addCell(new PdfPCell(new Phrase(log.getComments() != null ? log.getComments() : "", FontFactory.getFont(FontFactory.HELVETICA, 9))));
            }

            if (logs.isEmpty()) {
                PdfPCell emptyCell = new PdfPCell(new Phrase("Belum ada riwayat persetujuan.", FontFactory.getFont(FontFactory.HELVETICA_ITALIC, 9)));
                emptyCell.setColspan(5);
                emptyCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                logsTable.addCell(emptyCell);
            }

            document.add(logsTable);

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Gagal menghasilkan PDF summary: " + e.getMessage(), e);
        }
    }
}
