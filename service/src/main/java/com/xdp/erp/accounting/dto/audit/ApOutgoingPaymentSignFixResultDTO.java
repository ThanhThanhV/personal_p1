package com.xdp.erp.accounting.dto.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApOutgoingPaymentSignFixResultDTO {
    private Long companyId;
    private boolean dryRun;             // true = chỉ xem trước, KHÔNG ghi DB
    private Integer returnedLimit;

    private int candidateCount;         // tổng số dòng ApTransDetails đủ điều kiện fix
    private int apDetailsUpdated;       // = candidateCount nếu dryRun=false đã chạy xong; 0 nếu dryRun=true
    private int headersAffected;        // số ApTransHeader (chứng từ) bị đụng tới

    // documentNumber của các chứng từ ĐÃ DUYỆT (transStage=approved) nằm trong candidates — các
    // chứng từ này đã sinh GlTransDetails từ dữ liệu AP sai dấu, nên sau khi apply xong (dryRun=false)
    // phải gọi tiếp POST /sign-convention-audit/fix-gl-sign để đồng bộ nốt bên GL.
    private List<String> approvedDocumentNumbersNeedingGlFix;

    private List<ApOutgoingPaymentSignFixCandidateDTO> candidates; // đã cắt theo returnedLimit
}
