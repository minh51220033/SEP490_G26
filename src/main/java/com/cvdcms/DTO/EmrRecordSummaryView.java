package com.cvdcms.DTO;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.User;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.EmrRecordStatus;
import com.cvdcms.entity.vo.EmrRecordVO;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class EmrRecordSummaryView {
    private final Long recordId;
    private final Long id;
    private final String recordCode;
    private final String code;
    private final Visit visit;
    private final String visitCode;
    private final Branch branch;
    private final String doctorName;
    private final User createdBy;
    private final Integer currentVersionNumber;
    private final Integer versionNumber;
    private final EmrRecordStatus status;
    private final LocalDateTime updatedAt;

    public EmrRecordSummaryView(Long recordId,
                                String recordCode,
                                Visit visit,
                                Branch branch,
                                String doctorName,
                                User createdBy,
                                Integer currentVersionNumber,
                                EmrRecordStatus status,
                                LocalDateTime updatedAt) {
        this.recordId = recordId;
        this.id = recordId;
        this.recordCode = recordCode;
        this.code = recordCode;
        this.visit = visit;
        this.visitCode = visit != null ? visit.getVisitCode() : null;
        this.branch = branch;
        this.doctorName = doctorName;
        this.createdBy = createdBy;
        this.currentVersionNumber = currentVersionNumber;
        this.versionNumber = currentVersionNumber;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public static EmrRecordSummaryView fromVisit(Visit visit) {
        if (visit == null || visit.getEmrRecord() == null) {
            return null;
        }
        EmrRecordVO emr = visit.getEmrRecord();
        boolean softDeleted = emr.getVersions() != null && !emr.getVersions().isEmpty()
                && emr.getVersions().stream().anyMatch(v -> Boolean.TRUE.equals(v.getIsDeleted()));
        if (softDeleted) {
            return null;
        }
        String doctorName = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getFullName() : null;
        return new EmrRecordSummaryView(
                visit.getVisitId(),
                emr.getRecordCode(),
                visit,
                visit.getBranch(),
                doctorName,
                visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getUser() : null,
                emr.getCurrentVersionNumber() != null ? emr.getCurrentVersionNumber() : 1,
                emr.getStatus(),
                emr.getUpdatedAt()
        );
    }
}
