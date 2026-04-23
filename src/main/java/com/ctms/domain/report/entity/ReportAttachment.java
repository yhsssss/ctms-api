package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "REPORT_ATTACHMENT")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportAttachment extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_path", nullable = false, length = 500)
    private String filePath;

    @Column(name = "file_type", length = 100)
    private String fileType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    public static ReportAttachment of(Report report, String fileName, String filePath,
                                      String fileType, User uploadedBy) {
        ReportAttachment attachment = new ReportAttachment();
        attachment.report = report;
        attachment.fileName = fileName;
        attachment.filePath = filePath;
        attachment.fileType = fileType;
        attachment.uploadedBy = uploadedBy;
        return attachment;
    }
}
